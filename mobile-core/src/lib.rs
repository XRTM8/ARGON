use argon_downloader_core::{
    antivirus, disk, huggingface, is_magnet_uri, parse_magnet_uri, parse_torrent_bytes,
    probe_resource,
    resolver::{detect_platform, sanitize_filename},
    social::fetch_social_bundle,
    zip_peek::{self, RemoteZipEntry},
    AddTaskRequest, Config as DownloaderConfig, DownloadTask, DownloaderService, MediaMetadata,
    QueueId,
};
use argon_flow_core::{clean_text, Config as FlowConfig, FlowService};
use std::{collections::HashMap, path::PathBuf, sync::Arc};
use tokio::runtime::Runtime;

uniffi::setup_scaffolding!();

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum MobileError {
    #[error("{reason}")]
    Message { reason: String },
}

impl From<String> for MobileError {
    fn from(reason: String) -> Self {
        Self::Message { reason }
    }
}

fn parse_optional_headers(
    headers_json: Option<String>,
) -> Result<Option<HashMap<String, String>>, MobileError> {
    match headers_json {
        Some(raw) if !raw.trim().is_empty() => {
            let parsed = serde_json::from_str(&raw).map_err(|e| MobileError::Message {
                reason: format!("Invalid headers JSON: {e}"),
            })?;
            Ok(Some(parsed))
        }
        _ => Ok(None),
    }
}

fn parse_queue_id(raw: &str) -> Result<QueueId, MobileError> {
    match raw.trim().to_ascii_lowercase().as_str() {
        "" | "main" => Ok(QueueId::Main),
        "night" => Ok(QueueId::Night),
        "media" => Ok(QueueId::Media),
        other => Err(MobileError::Message {
            reason: format!("Unknown queue_id: {other}"),
        }),
    }
}

fn map_ser_err(label: &str, err: serde_json::Error) -> MobileError {
    MobileError::Message {
        reason: format!("Failed to serialize {label}: {err}"),
    }
}

#[uniffi::export(callback_interface)]
pub trait MobileEventListener: Send + Sync {
    fn on_downloader_event(&self, event_json: String);
    fn on_flow_event(&self, event_json: String);
}

#[derive(uniffi::Object)]
pub struct ArgonMobileEngine {
    runtime: Runtime,
    downloader: Arc<DownloaderService>,
    flow: Arc<FlowService>,
}

#[uniffi::export]
impl ArgonMobileEngine {
    #[uniffi::constructor]
    pub fn new(
        state_dir: String,
        download_dir: String,
        flow_storage_dir: String,
        flow_receive_dir: String,
        device_name: String,
        listener: Box<dyn MobileEventListener>,
    ) -> Result<Arc<Self>, MobileError> {
        let runtime = tokio::runtime::Builder::new_multi_thread()
            .enable_all()
            .build()
            .map_err(|e| MobileError::Message {
                reason: format!("Failed to create Tokio runtime: {e}"),
            })?;

        let listener: Arc<dyn MobileEventListener> = Arc::from(listener);

        let dl_config = DownloaderConfig {
            state_dir: PathBuf::from(&state_dir),
            default_download_dir: PathBuf::from(&download_dir),
            is_android: true,
        };

        let dl_listener = listener.clone();
        let downloader = runtime
            .block_on(DownloaderService::new(dl_config, None, move |event| {
                if let Ok(json) = serde_json::to_string(&event) {
                    dl_listener.on_downloader_event(json);
                }
            }))
            .map_err(MobileError::from)?;

        let flow_config = FlowConfig::desktop(
            PathBuf::from(&flow_storage_dir),
            PathBuf::from(&flow_receive_dir),
            device_name,
        );

        let flow_listener = listener;
        let flow = runtime
            .block_on(FlowService::new(flow_config, move |event| {
                if let Ok(json) = serde_json::to_string(&event) {
                    flow_listener.on_flow_event(json);
                }
            }))
            .map_err(MobileError::from)?;

        Ok(Arc::new(Self {
            runtime,
            downloader,
            flow,
        }))
    }

    pub fn downloader_snapshot_json(&self) -> Result<String, MobileError> {
        let snapshot = self.runtime.block_on(self.downloader.snapshot());
        serde_json::to_string(&snapshot).map_err(|e| MobileError::Message {
            reason: format!("Failed to serialize downloader snapshot: {e}"),
        })
    }

    pub fn add_download(
        &self,
        url: String,
        filename: Option<String>,
    ) -> Result<String, MobileError> {
        self.add_download_advanced(url, filename, None, None, None)
    }

    pub fn add_download_advanced(
        &self,
        url: String,
        filename: Option<String>,
        segment_count: Option<u32>,
        expected_sha256: Option<String>,
        headers_json: Option<String>,
    ) -> Result<String, MobileError> {
        self.add_download_with_media(
            url,
            filename,
            segment_count,
            expected_sha256,
            headers_json,
            None,
            None,
        )
    }

    #[allow(clippy::too_many_arguments)]
    pub fn add_download_with_media(
        &self,
        url: String,
        filename: Option<String>,
        segment_count: Option<u32>,
        expected_sha256: Option<String>,
        headers_json: Option<String>,
        media_info_json: Option<String>,
        mirrors: Option<Vec<String>>,
    ) -> Result<String, MobileError> {
        let headers: Option<HashMap<String, String>> = match headers_json {
            Some(raw) if !raw.trim().is_empty() => {
                let parsed = serde_json::from_str(&raw).map_err(|e| MobileError::Message {
                    reason: format!("Invalid headers JSON: {e}"),
                })?;
                Some(parsed)
            }
            _ => None,
        };
        let media_info: Option<MediaMetadata> = match media_info_json {
            Some(raw) if !raw.trim().is_empty() => {
                let parsed = serde_json::from_str(&raw).map_err(|e| MobileError::Message {
                    reason: format!("Invalid media info JSON: {e}"),
                })?;
                Some(parsed)
            }
            _ => None,
        };
        let req = AddTaskRequest {
            url,
            filename,
            segment_count,
            expected_sha256: expected_sha256.filter(|s| !s.trim().is_empty()),
            headers,
            post_body: None,
            method: None,
            media_info,
            queue_id: None,
            mirrors: mirrors.filter(|m| !m.is_empty()),
            queue_priority: None,
        };
        let task = self
            .runtime
            .block_on(self.downloader.add_task(req))
            .map_err(MobileError::from)?;
        serde_json::to_string(&task).map_err(|e| MobileError::Message {
            reason: format!("Failed to serialize task: {e}"),
        })
    }

    pub fn detect_url_platform(&self, url: String) -> String {
        detect_platform(&url).to_string()
    }

    pub fn probe_media(&self, url: String) -> Result<String, MobileError> {
        let client = self.downloader.http_client();
        let platform = detect_platform(&url).to_string();
        let bundle = self
            .runtime
            .block_on(fetch_social_bundle(&client, &url))
            .map_err(MobileError::from)?;
        let payload = serde_json::json!({
            "platform": platform,
            "title": bundle.title,
            "uploader": bundle.uploader,
            "thumbnail": bundle.thumbnail,
            "duration": bundle.duration,
            "formats": bundle.formats,
        });
        serde_json::to_string(&payload).map_err(|e| MobileError::Message {
            reason: format!("Failed to serialize media bundle: {e}"),
        })
    }

    pub fn clean_url(&self, text: String) -> String {
        clean_text(&text).0
    }

    pub fn pause_download(&self, id: String) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.downloader.pause_task(&id))
            .map_err(MobileError::from)
    }

    pub fn resume_download(&self, id: String, force: bool) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.downloader.resume_task(&id, force))
            .map_err(MobileError::from)
    }

    pub fn remove_download(&self, id: String, delete_file: bool) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.downloader.remove_task(&id, delete_file))
            .map_err(MobileError::from)
    }

    pub fn restart_download(&self, id: String) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.downloader.restart_task(&id))
            .map_err(MobileError::from)
    }

    pub fn refresh_download_url(&self, id: String, new_url: String) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.downloader.refresh_task_url(&id, new_url))
            .map_err(MobileError::from)
    }

    pub fn verify_download_hash(&self, id: String) -> Result<Option<String>, MobileError> {
        self.runtime
            .block_on(self.downloader.verify_task_hash(&id))
            .map_err(MobileError::from)
    }

    pub fn set_download_speed_limit(&self, id: String, bytes_per_sec: u64) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.downloader.set_task_speed_limit(&id, bytes_per_sec))
            .map_err(MobileError::from)
    }

    pub fn completed_download_path(&self, id: String) -> Result<String, MobileError> {
        let path = self
            .runtime
            .block_on(self.downloader.completed_download_path(&id))
            .map_err(MobileError::from)?;
        Ok(path.to_string_lossy().into_owned())
    }

    pub fn pause_all(&self) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.downloader.pause_all())
            .map_err(MobileError::from)
    }

    pub fn resume_all(&self) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.downloader.resume_all())
            .map_err(MobileError::from)
    }

    pub fn clear_completed(&self) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.downloader.clear_completed())
            .map_err(MobileError::from)
    }

    pub fn settings_json(&self) -> Result<String, MobileError> {
        let settings = self.runtime.block_on(self.downloader.settings());
        serde_json::to_string(&settings).map_err(|e| MobileError::Message {
            reason: format!("Failed to serialize settings: {e}"),
        })
    }

    pub fn update_settings_json(&self, patch_json: String) -> Result<String, MobileError> {
        let patch: argon_downloader_core::DownloaderSettingsPatch =
            serde_json::from_str(&patch_json).map_err(|e| MobileError::Message {
                reason: format!("Invalid settings patch JSON: {e}"),
            })?;
        let updated = self
            .runtime
            .block_on(self.downloader.update_settings(patch))
            .map_err(MobileError::from)?;
        serde_json::to_string(&updated).map_err(|e| MobileError::Message {
            reason: format!("Failed to serialize settings: {e}"),
        })
    }

    pub fn has_active_downloads(&self) -> bool {
        self.runtime.block_on(self.downloader.has_active_transfers())
    }

    pub fn flow_start(&self) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.flow.start())
            .map_err(MobileError::from)
    }

    pub fn flow_stop(&self) {
        self.runtime.block_on(self.flow.stop());
    }

    pub fn flow_snapshot_json(&self) -> Result<String, MobileError> {
        let snapshot = self.runtime.block_on(self.flow.snapshot());
        serde_json::to_string(&snapshot).map_err(|e| MobileError::Message {
            reason: format!("Failed to serialize flow snapshot: {e}"),
        })
    }

    pub fn flow_connect(&self, address: String) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.flow.connect(&address))
            .map_err(MobileError::from)
    }

    pub fn flow_pair_peer(&self, id: String) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.flow.pair_peer(&id))
            .map_err(MobileError::from)
    }

    pub fn flow_confirm_pairing(&self, id: String, accepted: bool) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.flow.confirm_pairing(&id, accepted))
            .map_err(MobileError::from)
    }

    pub fn flow_respond_incoming(&self, id: String, accepted: bool) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.flow.respond_incoming(&id, accepted))
            .map_err(MobileError::from)
    }

    pub fn flow_send_files(
        &self,
        peer_id: String,
        paths: Vec<String>,
    ) -> Result<Vec<String>, MobileError> {
        let path_bufs: Vec<PathBuf> = paths.into_iter().map(PathBuf::from).collect();
        let selected = self
            .runtime
            .block_on(self.flow.select_files(path_bufs))
            .map_err(MobileError::from)?;
        let ids: Vec<String> = selected.into_iter().map(|s| s.id).collect();
        self.runtime
            .block_on(self.flow.send_files(&peer_id, ids))
            .map_err(MobileError::from)
    }

    pub fn flow_send_text(&self, peer_id: String, text: String) -> Result<String, MobileError> {
        self.runtime
            .block_on(self.flow.send_text(&peer_id, text))
            .map_err(MobileError::from)
    }

    pub fn flow_cancel(&self, id: String) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.flow.cancel(&id))
            .map_err(MobileError::from)
    }

    pub fn flow_revoke(&self, id: String) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.flow.revoke(&id))
            .map_err(MobileError::from)
    }

    pub fn flow_remove_transfer(&self, id: String) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.flow.remove_transfer(&id))
            .map_err(MobileError::from)
    }

    pub fn flow_clear_finished(&self) -> Result<u64, MobileError> {
        let removed = self
            .runtime
            .block_on(self.flow.clear_finished())
            .map_err(MobileError::from)?;
        Ok(removed as u64)
    }

    pub fn dl_add_batch(
        &self,
        urls: Vec<String>,
        segment_count: Option<u32>,
        queue_id: Option<String>,
    ) -> Result<String, MobileError> {
        let parsed_queue = match queue_id {
            Some(ref q) if !q.trim().is_empty() => Some(parse_queue_id(q)?),
            _ => None,
        };
        let reqs: Vec<AddTaskRequest> = urls
            .into_iter()
            .filter_map(|raw| {
                let trimmed = raw.trim();
                if trimmed.is_empty() {
                    None
                } else {
                    Some(AddTaskRequest {
                        url: trimmed.to_owned(),
                        filename: None,
                        segment_count,
                        expected_sha256: None,
                        headers: None,
                        post_body: None,
                        method: None,
                        media_info: None,
                        queue_id: parsed_queue.clone(),
                        mirrors: None,
                        queue_priority: None,
                    })
                }
            })
            .collect();
        let tasks = self
            .runtime
            .block_on(self.downloader.add_tasks_batch(reqs))
            .map_err(MobileError::from)?;
        serde_json::to_string(&tasks).map_err(|e| map_ser_err("batch tasks", e))
    }

    pub fn dl_set_task_queue(&self, id: String, queue_id: String) -> Result<(), MobileError> {
        let parsed_queue = parse_queue_id(&queue_id)?;
        self.runtime
            .block_on(self.downloader.set_task_queue(&id, parsed_queue))
            .map_err(MobileError::from)
    }

    pub fn dl_set_task_priority(&self, id: String, priority: i32) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.downloader.set_task_priority(&id, priority))
            .map_err(MobileError::from)
    }

    pub fn dl_bump_task_queue(&self, id: String, top: bool) -> Result<(), MobileError> {
        self.runtime
            .block_on(self.downloader.bump_task_queue(&id, top))
            .map_err(MobileError::from)
    }

    pub fn dl_migrate_legacy(&self, tasks_json: String) -> Result<u64, MobileError> {
        let tasks: Vec<DownloadTask> =
            serde_json::from_str(&tasks_json).map_err(|e| MobileError::Message {
                reason: format!("Invalid legacy tasks JSON: {e}"),
            })?;
        let migrated = self
            .runtime
            .block_on(self.downloader.migrate_legacy_tasks(tasks))
            .map_err(MobileError::from)?;
        Ok(migrated as u64)
    }

    pub fn poll_telemetry_bytes(&self) -> Vec<u8> {
        self.downloader.snapshot_telemetry_binary()
    }

    pub fn probe_url_json(
        &self,
        url: String,
        headers_json: Option<String>,
    ) -> Result<String, MobileError> {
        let headers = parse_optional_headers(headers_json)?;
        let client = self.downloader.http_client();
        let probe = self
            .runtime
            .block_on(probe_resource(&client, &url, headers.as_ref()))
            .map_err(MobileError::from)?;
        serde_json::to_string(&probe).map_err(|e| map_ser_err("probe result", e))
    }

    pub fn parse_torrent_json(&self, raw_uri_or_path: String) -> Result<String, MobileError> {
        let meta = if is_magnet_uri(&raw_uri_or_path) {
            parse_magnet_uri(&raw_uri_or_path).map_err(MobileError::from)?
        } else {
            let path = PathBuf::from(raw_uri_or_path.trim());
            let file_meta = std::fs::metadata(&path).map_err(|e| MobileError::Message {
                reason: format!("Failed to read torrent file metadata: {e}"),
            })?;
            if !file_meta.is_file() {
                return Err(MobileError::Message {
                    reason: "Torrent path is not a regular file".into(),
                });
            }
            if file_meta.len() > 16 * 1024 * 1024 {
                return Err(MobileError::Message {
                    reason: "Torrent file exceeds maximum allowed size (16 MiB)".into(),
                });
            }
            let bytes = std::fs::read(&path).map_err(|e| MobileError::Message {
                reason: format!("Failed to read torrent file: {e}"),
            })?;
            parse_torrent_bytes(&bytes).map_err(MobileError::from)?
        };
        serde_json::to_string(&meta).map_err(|e| map_ser_err("torrent metadata", e))
    }

    pub fn zip_peek_list_json(
        &self,
        url: String,
        headers_json: Option<String>,
    ) -> Result<String, MobileError> {
        let headers = parse_optional_headers(headers_json)?;
        let client = self.downloader.http_client();
        let entries = self
            .runtime
            .block_on(zip_peek::list_remote_zip(&client, &url, headers.as_ref()))
            .map_err(MobileError::from)?;
        serde_json::to_string(&entries).map_err(|e| map_ser_err("zip entries", e))
    }

    pub fn zip_peek_extract(
        &self,
        url: String,
        entry_json: String,
        dest_path: String,
        headers_json: Option<String>,
    ) -> Result<u64, MobileError> {
        let entry: RemoteZipEntry =
            serde_json::from_str(&entry_json).map_err(|e| MobileError::Message {
                reason: format!("Invalid ZIP entry JSON: {e}"),
            })?;
        let headers = parse_optional_headers(headers_json)?;
        let client = self.downloader.http_client();
        let raw_dest = PathBuf::from(dest_path.trim());
        let leaf = raw_dest
            .file_name()
            .and_then(|n| n.to_str())
            .map(sanitize_filename)
            .unwrap_or_else(|| format!("extracted_{}.bin", entry.index));
        let base_dir = self.runtime.block_on(async {
            let dir = self.downloader.settings().await.default_directory;
            PathBuf::from(dir.trim())
        });
        let dest = if base_dir.as_os_str().is_empty() || !base_dir.is_absolute() {
            return Err(MobileError::Message {
                reason: "Default download directory is not configured".into(),
            });
        } else {
            base_dir.join(leaf)
        };
        if disk::is_forbidden_system_path(&dest) {
            return Err(MobileError::Message {
                reason: "Refusing to write into a protected system path".into(),
            });
        }
        self.runtime
            .block_on(zip_peek::extract_remote_zip_entry(
                &client,
                &url,
                headers.as_ref(),
                &entry,
                &dest,
            ))
            .map_err(MobileError::from)
    }

    pub fn hf_fetch_repo_json(
        &self,
        input: String,
        use_mirror: bool,
        token: Option<String>,
    ) -> Result<String, MobileError> {
        let client = self.downloader.http_client();
        let summary = self
            .runtime
            .block_on(huggingface::fetch_hf_repo(
                &client,
                &input,
                use_mirror,
                token.as_deref(),
            ))
            .map_err(MobileError::from)?;
        serde_json::to_string(&summary).map_err(|e| map_ser_err("Hugging Face repo summary", e))
    }

    pub fn antivirus_scan_file_json(
        &self,
        kind: Option<String>,
        path: String,
    ) -> Result<String, MobileError> {
        let target = PathBuf::from(path.trim());
        let canonical = std::fs::canonicalize(&target).map_err(|e| MobileError::Message {
            reason: format!("Target file unavailable: {e}"),
        })?;
        if !canonical.is_file() || disk::is_forbidden_system_path(&canonical) {
            return Err(MobileError::Message {
                reason: "Security violation: access to this path is restricted".into(),
            });
        }
        let result = self.runtime.block_on(antivirus::scan_file(
            kind.as_deref().unwrap_or("auto"),
            None,
            &canonical,
        ));
        serde_json::to_string(&result).map_err(|e| map_ser_err("antivirus scan result", e))
    }

    pub fn shutdown(&self) {
        self.runtime.block_on(async {
            self.flow.stop().await;
            self.downloader.shutdown().await;
        });
    }
}
