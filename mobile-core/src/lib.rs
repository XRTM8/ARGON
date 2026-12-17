use argon_downloader_core::{
    resolver::detect_platform, social::fetch_social_bundle, AddTaskRequest,
    Config as DownloaderConfig, DownloaderService, MediaMetadata,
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

    pub fn shutdown(&self) {
        self.runtime.block_on(async {
            self.flow.stop().await;
            self.downloader.shutdown().await;
        });
    }
}
