use serde::Serialize;
use sha2::{Digest, Sha256};
use std::{
    io,
    path::{Path, PathBuf},
    sync::{Arc, Mutex},
};
use tokio::sync::{mpsc, oneshot};

pub const WRITE_BUFFER_CAP: usize = 512 * 1024;
pub const COALESCED_FLUSH_THRESHOLD: usize = 256 * 1024;
const MAX_POOLED_BUFFERS: usize = 64;

fn write_all_at(file: &std::fs::File, mut offset: u64, mut data: &[u8]) -> io::Result<()> {
    #[cfg(windows)]
    use std::os::windows::fs::FileExt;
    #[cfg(unix)]
    use std::os::unix::fs::FileExt;

    while !data.is_empty() {
        #[cfg(windows)]
        let written = file.seek_write(data, offset)?;
        #[cfg(unix)]
        let written = file.write_at(data, offset)?;

        if written == 0 {
            return Err(io::Error::new(
                io::ErrorKind::WriteZero,
                "failed to write whole buffer",
            ));
        }
        data = &data[written..];
        offset += written as u64;
    }
    Ok(())
}

#[cfg(windows)]
fn set_sparse(file: &std::fs::File, sparse: bool) -> io::Result<()> {
    use std::os::windows::io::AsRawHandle;
    use windows_sys::Win32::System::IO::DeviceIoControl;
    use windows_sys::Win32::System::Ioctl::{FILE_SET_SPARSE_BUFFER, FSCTL_SET_SPARSE};

    let input = FILE_SET_SPARSE_BUFFER { SetSparse: sparse };
    let mut returned = 0u32;
    let ok = unsafe {
        DeviceIoControl(
            file.as_raw_handle() as _,
            FSCTL_SET_SPARSE,
            &input as *const FILE_SET_SPARSE_BUFFER as *const core::ffi::c_void,
            std::mem::size_of::<FILE_SET_SPARSE_BUFFER>() as u32,
            std::ptr::null_mut(),
            0,
            &mut returned,
            std::ptr::null_mut(),
        )
    };
    if ok == 0 {
        Err(io::Error::last_os_error())
    } else {
        Ok(())
    }
}

fn preallocate_file(file: &std::fs::File, len: u64) -> io::Result<()> {
    if len == 0 {
        return file.set_len(0);
    }
    #[cfg(windows)]
    {
        use std::os::windows::io::AsRawHandle;
        use windows_sys::Win32::Storage::FileSystem::{
            FileAllocationInfo, SetFileInformationByHandle, FILE_ALLOCATION_INFO,
        };

        // Mark sparse before sizing so out-of-order segment writes do not trigger NTFS zero-fill stalls.
        let _ = set_sparse(file, true);

        // 1. Set logical file size
        file.set_len(len)?;

        // 2. Commit physical NTFS cluster allocation (FileAllocationInfo)
        let handle = file.as_raw_handle() as windows_sys::Win32::Foundation::HANDLE;
        let mut alloc_info = FILE_ALLOCATION_INFO {
            AllocationSize: len as i64,
        };
        unsafe {
            let _ = SetFileInformationByHandle(
                handle,
                FileAllocationInfo,
                &mut alloc_info as *mut _ as *const _,
                std::mem::size_of::<FILE_ALLOCATION_INFO>() as u32,
            );
        }
        Ok(())
    }
    #[cfg(unix)]
    {
        #[cfg(target_os = "linux")]
        {
            use std::os::unix::io::AsRawFd;
            let fd = file.as_raw_fd();
            let ret = unsafe { libc::posix_fallocate(fd, 0, len as libc::off_t) };
            if ret != 0 {
                file.set_len(len)?;
            }
            Ok(())
        }
        #[cfg(not(target_os = "linux"))]
        {
            file.set_len(len)
        }
    }
    #[cfg(not(any(windows, unix)))]
    {
        file.set_len(len)
    }
}

enum WriteCmd {
    Truncate { reply: oneshot::Sender<Result<(), String>> },
    Preallocate { len: u64, reply: oneshot::Sender<Result<(), String>> },
    Write { offset: u64, buf: Vec<u8>, permit: Option<tokio::sync::OwnedSemaphorePermit> },
    Flush { reply: oneshot::Sender<Result<(), String>> },
    Sync { reply: oneshot::Sender<Result<(), String>> },
    ClearSparse { reply: oneshot::Sender<()> },
}

/// Shared single-file disk writer: one OS thread and one file handle shared across all segments of a task.
pub struct CoalescedDiskWriter {
    tx: mpsc::Sender<WriteCmd>,
    pool: Arc<Mutex<Vec<Vec<u8>>>>,
    error: Arc<Mutex<Option<String>>>,
    memory_budget: Option<Arc<tokio::sync::Semaphore>>,
}

impl CoalescedDiskWriter {
    pub fn open(path: &Path) -> Result<Arc<Self>, String> {
        Self::open_with_budget(path, None)
    }

    pub fn open_with_budget(
        path: &Path,
        memory_budget: Option<Arc<tokio::sync::Semaphore>>,
    ) -> Result<Arc<Self>, String> {
        let file = std::fs::OpenOptions::new()
            .write(true)
            .open(path)
            .map_err(|e| format!("Cannot open destination: {e}"))?;
        let (tx, mut rx) = mpsc::channel::<WriteCmd>(128);
        let pool = Arc::new(Mutex::new(Vec::<Vec<u8>>::with_capacity(MAX_POOLED_BUFFERS)));
        let pool_worker = pool.clone();
        let error = Arc::new(Mutex::new(None));
        let error_worker = error.clone();

        std::thread::Builder::new()
            .name("argon-disk".into())
            .spawn(move || {
                let mut sticky_err: Option<String> = None;
                while let Some(cmd) = rx.blocking_recv() {
                    match cmd {
                        WriteCmd::Truncate { reply } => {
                            let res = match file.set_len(0) {
                                Ok(()) => Ok(()),
                                Err(e) => {
                                    let msg = format!("Cannot reset destination: {e}");
                                    sticky_err = Some(msg.clone());
                                    if let Ok(mut g) = error_worker.lock() {
                                        *g = Some(msg.clone());
                                    }
                                    Err(msg)
                                }
                            };
                            let _ = reply.send(res);
                        }
                        WriteCmd::Preallocate { len, reply } => {
                            let res = match preallocate_file(&file, len) {
                                Ok(()) => Ok(()),
                                Err(e) => {
                                    let msg = format!("Cannot preallocate destination: {e}");
                                    sticky_err = Some(msg.clone());
                                    if let Ok(mut g) = error_worker.lock() {
                                        *g = Some(msg.clone());
                                    }
                                    Err(msg)
                                }
                            };
                            let _ = reply.send(res);
                        }
                        WriteCmd::Write { offset, mut buf, permit } => {
                            if sticky_err.is_none() && !buf.is_empty() {
                                if let Err(e) = write_all_at(&file, offset, &buf) {
                                    let msg = format!("Disk write failed: {e}");
                                    sticky_err = Some(msg.clone());
                                    if let Ok(mut g) = error_worker.lock() {
                                        *g = Some(msg);
                                    }
                                }
                            }
                            drop(permit);
                            buf.clear();
                            if buf.capacity() <= WRITE_BUFFER_CAP * 2 {
                                if let Ok(mut guard) = pool_worker.lock() {
                                    if guard.len() < MAX_POOLED_BUFFERS {
                                        guard.push(buf);
                                    }
                                }
                            }
                        }
                        WriteCmd::Flush { reply } => {
                            let res = if let Some(ref err) = sticky_err {
                                Err(err.clone())
                            } else {
                                use std::io::Write;
                                (&file)
                                    .flush()
                                    .map_err(|e| format!("Disk flush failed: {e}"))
                            };
                            let _ = reply.send(res);
                        }
                        WriteCmd::Sync { reply } => {
                            let res = if let Some(ref err) = sticky_err {
                                Err(err.clone())
                            } else {
                                use std::io::Write;
                                (&file)
                                    .flush()
                                    .map_err(|e| format!("Disk flush failed: {e}"))
                                    .and_then(|()| {
                                        file.sync_all()
                                            .map_err(|e| format!("Disk sync failed: {e}"))
                                    })
                            };
                            let _ = reply.send(res);
                        }
                        WriteCmd::ClearSparse { reply } => {
                            #[cfg(windows)]
                            {
                                let _ = set_sparse(&file, false);
                            }
                            let _ = reply.send(());
                        }
                    }
                }
            })
            .map_err(|e| format!("Cannot start disk writer: {e}"))?;

        Ok(Arc::new(Self {
            tx,
            pool,
            error,
            memory_budget,
        }))
    }

    fn take_buffer(&self) -> Vec<u8> {
        if let Ok(mut guard) = self.pool.lock() {
            if let Some(mut buf) = guard.pop() {
                buf.clear();
                return buf;
            }
        }
        Vec::with_capacity(WRITE_BUFFER_CAP)
    }

    pub async fn truncate(&self) -> Result<(), String> {
        let (reply, rx) = oneshot::channel();
        self.tx
            .send(WriteCmd::Truncate { reply })
            .await
            .map_err(|_| "Disk writer stopped".to_string())?;
        rx.await.map_err(|_| "Disk writer stopped".to_string())?
    }

    pub async fn preallocate(&self, len: u64) -> Result<(), String> {
        let (reply, rx) = oneshot::channel();
        self.tx
            .send(WriteCmd::Preallocate { len, reply })
            .await
            .map_err(|_| "Disk writer stopped".to_string())?;
        rx.await.map_err(|_| "Disk writer stopped".to_string())?
    }

    pub async fn write_chunk(&self, offset: u64, buf: Vec<u8>) -> Result<(), String> {
        if let Ok(guard) = self.error.lock() {
            if let Some(ref err) = *guard {
                return Err(err.clone());
            }
        }
        if buf.is_empty() {
            return Ok(());
        }
        let permit = if let Some(ref budget) = self.memory_budget {
            let cost = buf.len().min(64 * 1024 * 1024).max(1) as u32;
            Some(
                budget
                    .clone()
                    .acquire_many_owned(cost)
                    .await
                    .map_err(|_| "Disk memory budget closed".to_string())?,
            )
        } else {
            None
        };
        self.tx
            .send(WriteCmd::Write {
                offset,
                buf,
                permit,
            })
            .await
            .map_err(|_| "Disk writer stopped".to_string())
    }

    pub async fn finish_sparse(&self) {
        let (reply, rx) = oneshot::channel();
        if self.tx.send(WriteCmd::ClearSparse { reply }).await.is_ok() {
            let _ = rx.await;
        }
    }

    pub async fn flush(&self) -> Result<(), String> {
        let (reply, rx) = oneshot::channel();
        self.tx
            .send(WriteCmd::Flush { reply })
            .await
            .map_err(|_| "Disk writer stopped".to_string())?;
        rx.await.map_err(|_| "Disk writer stopped".to_string())?
    }

    pub async fn sync(&self) -> Result<(), String> {
        let (reply, rx) = oneshot::channel();
        self.tx
            .send(WriteCmd::Sync { reply })
            .await
            .map_err(|_| "Disk writer stopped".to_string())?;
        rx.await.map_err(|_| "Disk writer stopped".to_string())?
    }
}

/// Per-segment coalescing buffer backed by a shared `CoalescedDiskWriter`.
pub struct SegmentWriter {
    disk: Arc<CoalescedDiskWriter>,
    active_buf: Vec<u8>,
    buf_start: u64,
}

impl SegmentWriter {
    pub fn new(disk: Arc<CoalescedDiskWriter>) -> Self {
        let active_buf = disk.take_buffer();
        Self {
            disk,
            active_buf,
            buf_start: 0,
        }
    }

    pub async fn truncate(&mut self) -> Result<(), String> {
        self.active_buf.clear();
        self.disk.truncate().await
    }

    pub async fn push(&mut self, offset: u64, slice: &[u8]) -> Result<(), String> {
        if slice.is_empty() {
            return Ok(());
        }
        if !self.active_buf.is_empty() && self.buf_start + self.active_buf.len() as u64 != offset {
            self.flush_buffer().await?;
        }
        if self.active_buf.is_empty() {
            self.buf_start = offset;
        }
        self.active_buf.extend_from_slice(slice);
        if self.active_buf.len() >= COALESCED_FLUSH_THRESHOLD {
            self.flush_buffer().await?;
        }
        Ok(())
    }

    pub async fn flush_buffer(&mut self) -> Result<(), String> {
        if self.active_buf.is_empty() {
            return Ok(());
        }
        let next = self.disk.take_buffer();
        let full = std::mem::replace(&mut self.active_buf, next);
        self.disk.write_chunk(self.buf_start, full).await
    }

    pub async fn flush(&mut self) -> Result<(), String> {
        self.flush_buffer().await?;
        self.disk.flush().await
    }

    pub async fn sync(&mut self) -> Result<(), String> {
        self.flush_buffer().await?;
        self.disk.sync().await
    }
}

pub fn save_json_atomic_blocking(path: &Path, value: &impl Serialize) -> Result<(), String> {
    use std::io::Write;
    if let Some(parent) = path.parent() {
        std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
    }
    let tmp = path.with_extension(format!("{}.tmp", uuid::Uuid::new_v4().simple()));
    let bytes = serde_json::to_vec(value).map_err(|e| e.to_string())?;
    {
        let mut file = std::fs::OpenOptions::new()
            .write(true)
            .create_new(true)
            .open(&tmp)
            .map_err(|e| e.to_string())?;
        file.write_all(&bytes)
            .and_then(|_| file.sync_all())
            .map_err(|e| e.to_string())?;
    }
    replace_file_atomic(&tmp, path).map_err(|e| {
        let _ = std::fs::remove_file(&tmp);
        e.to_string()
    })
}

pub async fn save_json_atomic(path: PathBuf, bytes: Vec<u8>) -> Result<(), String> {
    tokio::task::spawn_blocking(move || {
        use std::io::Write;
        if let Some(parent) = path.parent() {
            std::fs::create_dir_all(parent).map_err(|e| e.to_string())?;
        }
        let tmp = path.with_extension(format!("{}.tmp", uuid::Uuid::new_v4().simple()));
        {
            let mut file = std::fs::OpenOptions::new()
                .write(true)
                .create_new(true)
                .open(&tmp)
                .map_err(|e| e.to_string())?;
            file.write_all(&bytes)
                .and_then(|_| file.sync_all())
                .map_err(|e| e.to_string())?;
        }
        replace_file_atomic(&tmp, &path).map_err(|e| {
            let _ = std::fs::remove_file(&tmp);
            e.to_string()
        })
    })
    .await
    .map_err(|e| e.to_string())?
}

#[cfg(windows)]
fn replace_file_atomic(source: &Path, target: &Path) -> io::Result<()> {
    use std::os::windows::ffi::OsStrExt;
    use windows_sys::Win32::Storage::FileSystem::{
        MoveFileExW, MOVEFILE_REPLACE_EXISTING, MOVEFILE_WRITE_THROUGH,
    };
    let src: Vec<u16> = source.as_os_str().encode_wide().chain(Some(0)).collect();
    let dst: Vec<u16> = target.as_os_str().encode_wide().chain(Some(0)).collect();
    for attempt in 0..5 {
        let ok = unsafe {
            MoveFileExW(
                src.as_ptr(),
                dst.as_ptr(),
                MOVEFILE_REPLACE_EXISTING | MOVEFILE_WRITE_THROUGH,
            )
        };
        if ok != 0 {
            return Ok(());
        }
        let err = io::Error::last_os_error();
        if err.kind() == io::ErrorKind::PermissionDenied && attempt < 4 {
            std::thread::sleep(std::time::Duration::from_millis(25 * (attempt + 1)));
            continue;
        }
        return Err(err);
    }
    Err(io::Error::last_os_error())
}

#[cfg(not(windows))]
fn replace_file_atomic(source: &Path, target: &Path) -> io::Result<()> {
    std::fs::rename(source, target)
}

/// Strips Windows `\\?\` verbatim UNC prefix and lowercases for reliable prefix checks.
pub fn normalize_for_prefix_check(path: &Path) -> String {
    let raw = path.to_string_lossy();
    let stripped = if let Some(rest) = raw.strip_prefix(r"\\?\UNC\") {
        format!(r"\\{rest}")
    } else if let Some(rest) = raw.strip_prefix(r"\\?\") {
        rest.to_owned()
    } else {
        raw.into_owned()
    };
    stripped.to_ascii_lowercase().replace('/', "\\")
}

pub fn is_forbidden_system_path(canonical: &Path) -> bool {
    let norm = normalize_for_prefix_check(canonical);
    let unix_norm = canonical.to_string_lossy().to_ascii_lowercase();
    let forbidden_win = [
        r"c:\windows",
        r"c:\program files",
        r"c:\program files (x86)",
        r"c:\programdata",
    ];
    if forbidden_win.iter().any(|p| norm == *p || norm.starts_with(&format!("{p}\\"))) {
        return true;
    }
    let forbidden_unix = [
        "/etc", "/usr", "/bin", "/sbin", "/lib", "/system", "/library", "/boot", "/dev", "/proc",
        "/sys",
    ];
    forbidden_unix
        .iter()
        .any(|p| unix_norm == *p || unix_norm.starts_with(&format!("{p}/")))
}

pub async fn delete_safe_file(path: &Path, allowed_roots: &[PathBuf]) -> Result<(), String> {
    let meta = match tokio::fs::symlink_metadata(path).await {
        Ok(m) => m,
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => return Ok(()),
        Err(e) => return Err(e.to_string()),
    };
    if meta.file_type().is_symlink() {
        return Err("Security violation: cannot delete symlinks".into());
    }
    if !meta.is_file() {
        return Err("Security violation: destination must be a file, not a directory".into());
    }
    let canonical = tokio::fs::canonicalize(path)
        .await
        .map_err(|e| e.to_string())?;
    if is_forbidden_system_path(&canonical) {
        return Err("Security violation: cannot delete system protected files".into());
    }
    let mut in_allowed = false;
    for root in allowed_roots {
        if let Ok(c) = tokio::fs::canonicalize(root).await {
            if canonical.starts_with(&c) {
                in_allowed = true;
                break;
            }
        }
    }
    if !in_allowed {
        return Err("Security violation: target file is outside user allowed directories".into());
    }
    tokio::fs::remove_file(canonical)
        .await
        .map_err(|e| format!("Failed to delete file from disk: {e}"))
}

pub async fn prepare_destination_file(
    target_path: &Path,
    total_bytes: u64,
    fresh: bool,
    reset: bool,
) -> Result<PathBuf, String> {
    let mut target = target_path.to_path_buf();
    if let Some(parent) = target.parent() {
        tokio::fs::create_dir_all(parent)
            .await
            .map_err(|e| format!("Cannot create download folder: {e}"))?;
    }
    let file = if fresh {
        let original = target.clone();
        let file_name = original
            .file_name()
            .unwrap_or_default()
            .to_string_lossy()
            .into_owned();
        let (stem, ext) = crate::resolver::split_filename(&file_name);
        let mut attempt = 0;
        loop {
            match tokio::fs::OpenOptions::new()
                .write(true)
                .create_new(true)
                .open(&target)
                .await
            {
                Ok(file) => break file,
                Err(e) if e.kind() == io::ErrorKind::AlreadyExists => {
                    attempt += 1;
                    if attempt > 10000 {
                        return Err("Too many duplicate files in destination folder".into());
                    }
                    target = original.with_file_name(format!("{stem} ({attempt}){ext}"));
                }
                Err(e) => return Err(format!("Cannot create destination: {e}")),
            }
        }
    } else {
        tokio::fs::OpenOptions::new()
            .write(true)
            .open(&target)
            .await
            .map_err(|e| format!("Cannot resume destination (restart the download): {e}"))?
    };

    if (fresh || reset) && total_bytes > 0 {
        #[cfg(windows)]
        if let Ok(std_file) = file.try_clone().await {
            let std_file = std_file.into_std().await;
            let _ = set_sparse(&std_file, true);
        }
        file.set_len(total_bytes)
            .await
            .map_err(|e| format!("Cannot allocate download file: {e}"))?;
    } else if reset && total_bytes == 0 {
        file.set_len(0)
            .await
            .map_err(|e| format!("Cannot reset download file: {e}"))?;
    } else if total_bytes > 0 && file.metadata().await.map_err(|e| e.to_string())?.len() != total_bytes {
        return Err("Local file size changed; restart the download".into());
    }
    Ok(target)
}

pub async fn verify_file_sha256(path: &Path) -> Result<String, String> {
    if !path.exists() || !path.is_file() {
        return Err("Target file does not exist or is not a regular file".into());
    }
    let path = path.to_path_buf();
    tokio::task::spawn_blocking(move || {
        use std::io::Read;
        let mut file =
            std::fs::File::open(&path).map_err(|e| format!("Cannot open file for hashing: {e}"))?;
        let mut hasher = Sha256::new();
        let mut buffer = vec![0u8; 1024 * 1024];
        loop {
            let n = file
                .read(&mut buffer)
                .map_err(|e| format!("Read error: {e}"))?;
            if n == 0 {
                break;
            }
            hasher.update(&buffer[..n]);
        }
        Ok(format!("{:x}", hasher.finalize()))
    })
    .await
    .map_err(|e| e.to_string())?
}

pub fn local_hour() -> u8 {
    #[cfg(windows)]
    {
        use windows_sys::Win32::{Foundation::SYSTEMTIME, System::SystemInformation::GetLocalTime};
        let mut st: SYSTEMTIME = unsafe { std::mem::zeroed() };
        unsafe { GetLocalTime(&mut st) };
        st.wHour as u8
    }
    #[cfg(unix)]
    {
        unsafe {
            let mut t: libc::time_t = 0;
            libc::time(&mut t);
            let mut tm: libc::tm = std::mem::zeroed();
            libc::localtime_r(&t, &mut tm);
            tm.tm_hour.clamp(0, 23) as u8
        }
    }
    #[cfg(not(any(windows, unix)))]
    {
        0
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn windows_unc_forbidden_prefix_is_caught() {
        assert!(is_forbidden_system_path(Path::new(r"\\?\C:\Windows\System32\cmd.exe")));
        assert!(is_forbidden_system_path(Path::new(r"\\?\c:\Program Files\App\app.exe")));
        assert!(!is_forbidden_system_path(Path::new(r"\\?\C:\Users\Demo\Downloads\file.zip")));
    }
}
