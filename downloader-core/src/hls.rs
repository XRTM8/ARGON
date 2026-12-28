use reqwest::{Client, Url};
use std::{
    collections::HashMap,
    path::Path,
    sync::{
        atomic::{AtomicBool, Ordering},
        Arc,
    },
};
use tokio::io::AsyncWriteExt;

fn resolve_url(base: &str, candidate: &str) -> Result<String, String> {
    let trimmed = candidate.trim();
    let parsed = if trimmed.starts_with("http://") || trimmed.starts_with("https://") {
        Url::parse(trimmed).map_err(|e| format!("Invalid HLS segment URL: {e}"))?
    } else {
        let base_url = Url::parse(base).map_err(|e| format!("Invalid HLS base URL: {e}"))?;
        base_url
            .join(trimmed)
            .map_err(|e| format!("Cannot resolve HLS segment URL: {e}"))?
    };
    if !matches!(parsed.scheme(), "http" | "https") {
        return Err("Only HTTP and HTTPS HLS URLs are allowed".into());
    }
    Ok(parsed.to_string())
}

pub fn parse_master_playlist(base_url: &str, body: &str) -> Option<String> {
    let mut best_bw: u64 = 0;
    let mut best_url: Option<String> = None;
    let mut pending_bw: Option<u64> = None;

    for raw_line in body.lines() {
        let line = raw_line.trim();
        if line.is_empty() {
            continue;
        }
        if let Some(rest) = line.strip_prefix("#EXT-X-STREAM-INF:") {
            let mut bw = 0u64;
            for part in rest.split(',') {
                if let Some(val) = part.trim().strip_prefix("BANDWIDTH=") {
                    if let Ok(parsed) = val.trim().parse::<u64>() {
                        bw = parsed;
                    }
                }
            }
            pending_bw = Some(bw);
        } else if !line.starts_with('#') {
            if let Some(bw) = pending_bw.take() {
                if let Ok(resolved) = resolve_url(base_url, line) {
                    if best_url.is_none() || bw > best_bw {
                        best_bw = bw;
                        best_url = Some(resolved);
                    }
                }
            }
        }
    }
    best_url
}

pub fn parse_media_playlist(base_url: &str, body: &str) -> Result<Vec<String>, String> {
    let mut segments = Vec::new();
    for raw_line in body.lines() {
        let line = raw_line.trim();
        if line.is_empty() {
            continue;
        }
        if line.starts_with("#EXT-X-KEY:") && !line.contains("METHOD=NONE") {
            return Err("البث المشفر (AES/DRM) غير مدعوم على أندرويد حالياً".into());
        }
        if let Some(rest) = line.strip_prefix("#EXT-X-MAP:") {
            for part in rest.split(',') {
                if let Some(uri) = part.trim().strip_prefix("URI=") {
                    let clean = uri.trim().trim_matches('"');
                    if let Ok(resolved) = resolve_url(base_url, clean) {
                        segments.push(resolved);
                    }
                }
            }
            continue;
        }
        if !line.starts_with('#') {
            segments.push(resolve_url(base_url, line)?);
        }
    }
    if segments.is_empty() {
        return Err("قائمة البث HLS لا تحتوي على مقاطع قابلة للتنزيل".into());
    }
    Ok(segments)
}

pub async fn download_hls_stream(
    client: &Client,
    url: &str,
    headers: &HashMap<String, String>,
    dest_path: &Path,
    cancel_flag: &Arc<AtomicBool>,
    on_progress: impl Fn(u64, u64),
) -> Result<u64, String> {
    let header_map = crate::transfer::build_headers(Some(headers))?;
    let mut current_url = url.to_owned();
    let req_timeout = std::time::Duration::from_secs(30);
    let mut body = tokio::time::timeout(
        req_timeout,
        client.get(&current_url).headers(header_map.clone()).send(),
    )
    .await
    .map_err(|_| "انتهت مهلة جلب قائمة البث".to_owned())?
    .map_err(|e| format!("فشل جلب قائمة البث: {e}"))?
    .error_for_status()
    .map_err(|e| format!("خطأ في رابط البث: {e}"))?
    .text()
    .await
    .map_err(|e| format!("تعذر قراءة قائمة البث: {e}"))?;

    if let Some(variant_url) = parse_master_playlist(&current_url, &body) {
        current_url = variant_url;
        body = tokio::time::timeout(
            req_timeout,
            client.get(&current_url).headers(header_map.clone()).send(),
        )
        .await
        .map_err(|_| "انتهت مهلة جلب جودة البث".to_owned())?
        .map_err(|e| format!("فشل جلب جودة البث: {e}"))?
        .error_for_status()
        .map_err(|e| format!("خطأ في جودة البث: {e}"))?
        .text()
        .await
        .map_err(|e| format!("تعذر قراءة مقاطع البث: {e}"))?;
    }

    let segments = parse_media_playlist(&current_url, &body)?;
    if let Some(parent) = dest_path.parent() {
        tokio::fs::create_dir_all(parent)
            .await
            .map_err(|e| format!("Cannot create HLS destination dir: {e}"))?;
    }
    let mut file = tokio::fs::File::create(dest_path)
        .await
        .map_err(|e| format!("Cannot create HLS destination file: {e}"))?;

    let total_segs = segments.len() as u64;
    let mut total_bytes: u64 = 0;

    let result: Result<u64, String> = async {
        for (idx, seg_url) in segments.iter().enumerate() {
            if cancel_flag.load(Ordering::Acquire) {
                return Err("CANCELLED".into());
            }
            let mut last_err = None;
            let mut seg_bytes = None;
            for attempt in 0..2 {
                if cancel_flag.load(Ordering::Acquire) {
                    return Err("CANCELLED".into());
                }
                match tokio::time::timeout(
                    req_timeout,
                    client.get(seg_url).headers(header_map.clone()).send(),
                )
                .await
                {
                    Ok(Ok(resp)) => match resp.error_for_status() {
                        Ok(ok_resp) => match tokio::time::timeout(req_timeout, ok_resp.bytes()).await {
                            Ok(Ok(b)) => {
                                seg_bytes = Some(b);
                                break;
                            }
                            Ok(Err(e)) => last_err = Some(format!("تعذر قراءة مقطع البث #{}: {e}", idx + 1)),
                            Err(_) => last_err = Some(format!("انتهت مهلة قراءة مقطع البث #{}", idx + 1)),
                        },
                        Err(e) => last_err = Some(format!("خطأ في مقطع البث #{}: {e}", idx + 1)),
                    },
                    Ok(Err(e)) => last_err = Some(format!("فشل تنزيل مقطع البث #{}: {e}", idx + 1)),
                    Err(_) => last_err = Some(format!("انتهت مهلة تنزيل مقطع البث #{}", idx + 1)),
                }
                if attempt == 0 && !cancel_flag.load(Ordering::Acquire) {
                    tokio::time::sleep(std::time::Duration::from_millis(250)).await;
                }
            }
            let bytes = seg_bytes.ok_or_else(|| last_err.unwrap_or_else(|| "HLS segment failed".into()))?;

            file.write_all(&bytes)
                .await
                .map_err(|e| format!("فشل كتابة مقطع البث: {e}"))?;
            total_bytes += bytes.len() as u64;
            let avg_seg_size = total_bytes / ((idx as u64) + 1);
            let est_total = avg_seg_size.saturating_mul(total_segs).max(total_bytes);
            on_progress(total_bytes, est_total);
        }

        file.flush()
            .await
            .map_err(|e| format!("Failed to flush HLS file: {e}"))?;
        Ok(total_bytes)
    }
    .await;

    if result.is_err() {
        drop(file);
        let _ = tokio::fs::remove_file(dest_path).await;
    }
    result
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn selects_highest_bandwidth_variant_and_resolves_relative() {
        let master = r#"
#EXTM3U
#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
low/index.m3u8
#EXT-X-STREAM-INF:BANDWIDTH=3200000,RESOLUTION=1920x1080
hd/index.m3u8
"#;
        let picked = parse_master_playlist("https://cdn.example.com/video/master.m3u8", master);
        assert_eq!(
            picked.as_deref(),
            Some("https://cdn.example.com/video/hd/index.m3u8")
        );
    }

    #[test]
    fn parses_media_segments_and_rejects_encrypted_streams() {
        let media = r#"
#EXTM3U
#EXTINF:4.0,
seg1.ts
#EXTINF:4.0,
https://other.cdn.com/seg2.ts
"#;
        let segs = parse_media_playlist("https://cdn.example.com/video/hd/index.m3u8", media).unwrap();
        assert_eq!(
            segs,
            vec![
                "https://cdn.example.com/video/hd/seg1.ts",
                "https://other.cdn.com/seg2.ts",
            ]
        );

        let encrypted = "#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"key.bin\"\n#EXTINF:4.0,\nseg1.ts";
        assert!(parse_media_playlist("https://cdn.example.com/index.m3u8", encrypted).is_err());
    }
}
