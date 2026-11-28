//! Client-mode state. Holds the per-session [`LkTunnel`] and
//! exposes a tiny query surface for the HTTP UI.

use lktunnel::LkTunnel;
use parking_lot::Mutex;
use serde::Serialize;
use std::sync::Arc;
use std::time::{Duration, Instant};

/// Tracked client-mode session and reconnect backoff state.
#[derive(Default)]
pub struct ClientState {
    inner:     Mutex<Option<Inner>>,
    reconnect: Mutex<ReconnectState>,
}

struct Inner {
    tunnel:       Arc<LkTunnel>,
    socks5_port:  u16,
}

#[derive(Default)]
struct ReconnectState {
    active:        bool,
    attempt:       u32,
    max_attempts:  u32,
    retry_at:      Option<Instant>,
    reason:        Option<String>,
    rejected:      bool,
}

#[derive(Clone, Serialize, Default)]
#[serde(rename_all = "camelCase")]
pub struct ReconnectSnapshot {
    pub active:        bool,
    pub attempt:       u32,
    pub max_attempts:  u32,
    pub retry_in_secs: u64,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub reason:        Option<String>,
    pub rejected:      bool,
}

impl ClientState {
    pub fn new() -> Arc<Self> { Arc::new(Self::default()) }

    pub fn set_tunnel(&self, tunnel: Arc<LkTunnel>, socks5_port: u16) {
        *self.inner.lock() = Some(Inner { tunnel, socks5_port });
        self.clear_reconnect();
    }

    pub fn clear(&self) { *self.inner.lock() = None; }

    pub fn set_reconnecting(
        &self,
        attempt: u32,
        max_attempts: u32,
        delay: Duration,
        reason: impl Into<String>,
    ) {
        let mut r = self.reconnect.lock();
        r.active = true;
        r.attempt = attempt;
        r.max_attempts = max_attempts;
        r.retry_at = Some(Instant::now() + delay);
        r.reason = Some(reason.into());
        r.rejected = false;
    }

    pub fn set_stopped_reason(&self, reason: impl Into<String>, rejected: bool) {
        let mut r = self.reconnect.lock();
        r.active = false;
        r.attempt = 0;
        r.max_attempts = 0;
        r.retry_at = None;
        r.reason = Some(reason.into());
        r.rejected = rejected;
    }

    pub fn clear_reconnect(&self) {
        *self.reconnect.lock() = ReconnectState::default();
    }

    pub fn reconnect_snapshot(&self) -> ReconnectSnapshot {
        let r = self.reconnect.lock();
        let retry_in_secs = r.retry_at
            .and_then(|t| t.checked_duration_since(Instant::now()))
            .map(|d| d.as_secs() + u64::from(d.subsec_nanos() > 0))
            .unwrap_or(0);
        ReconnectSnapshot {
            active: r.active,
            attempt: r.attempt,
            max_attempts: r.max_attempts,
            retry_in_secs,
            reason: r.reason.clone(),
            rejected: r.rejected,
        }
    }

    pub async fn socks5_bound_port(&self) -> Option<u16> {
        self.inner.lock().as_ref().map(|i| i.socks5_port)
    }

    /// Strong handle to the active tunnel, if any. Useful for
    /// runtime mutations (toggle SOCKS5 on/off via the UI).
    /// Returns `None` when no client session is up. Currently
    /// unused — wired in once the SOCKS5 toggle and port-change
    /// HTTP endpoints land.
    #[allow(dead_code)]
    pub fn tunnel(&self) -> Option<Arc<LkTunnel>> {
        self.inner.lock().as_ref().map(|i| i.tunnel.clone())
    }

    /// Snapshot for the HTTP `/state` endpoint — connection flag,
    /// SOCKS5 port, RX/TX bytes. None when no client session is
    /// active.
    pub async fn snapshot(&self) -> Option<ClientSnapshot> {
        let inner = self.inner.lock();
        let i = inner.as_ref()?;
        let connected = i.tunnel.is_connected();
        let stats = i.tunnel.stats();
        Some(ClientSnapshot {
            socks5_port: i.socks5_port,
            connected,
            // stats layout: [rx_pkts, rx_bytes, tx_pkts, tx_bytes].
            rx_bytes: stats[1],
            tx_bytes: stats[3],
        })
    }
}

#[derive(Clone)]
pub struct ClientSnapshot {
    pub socks5_port: u16,
    pub connected:   bool,
    pub rx_bytes:    u64,
    pub tx_bytes:    u64,
}
