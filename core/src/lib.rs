//! Platform-independent foundations for Hopegame. Android-specific capabilities belong
//! behind adapters; this crate deliberately contains no provider keys or Android APIs.
use serde::{Deserialize, Serialize};
use std::{fs::{self, OpenOptions}, io::{self, Write}, path::Path};

/// A durable event in the session's authoritative, append-only history.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct Event {
    pub seq: u64,
    pub kind: String,
    pub payload: serde_json::Value,
}

/// Append-only newline-delimited event journal. Each event is flushed before append returns.
/// On open, invalid or unterminated tail bytes are truncated before appending can resume.
pub struct EventJournal {
    path: std::path::PathBuf,
    next_seq: u64,
}

impl EventJournal {
    pub fn open(path: impl AsRef<Path>) -> io::Result<Self> {
        let path = path.as_ref().to_path_buf();
        if let Some(parent) = path.parent() {
            fs::create_dir_all(parent)?;
        }
        let bytes = match fs::read(&path) {
            Ok(bytes) => bytes,
            Err(error) if error.kind() == io::ErrorKind::NotFound => Vec::new(),
            Err(error) => return Err(error),
        };
        let mut valid_len = 0usize;
        let mut next_seq = 0u64;
        for line in bytes.split_inclusive(|byte| *byte == b'\n') {
            if !line.ends_with(b"\n") {
                break;
            }
            let record = &line[..line.len() - 1];
            let event = match serde_json::from_slice::<Event>(record) {
                Ok(event) if event.seq == next_seq => event,
                _ => break,
            };
            valid_len += line.len();
            next_seq = event.seq.saturating_add(1);
        }
        if valid_len != bytes.len() {
            OpenOptions::new()
                .create(true)
                .write(true)
                .truncate(false)
                .open(&path)?
                .set_len(valid_len as u64)?;
        }
        Ok(Self { path, next_seq })
    }

    pub fn append(
        &mut self,
        kind: impl Into<String>,
        payload: serde_json::Value,
    ) -> io::Result<Event> {
        let event = Event {
            seq: self.next_seq,
            kind: kind.into(),
            payload,
        };
        let mut bytes = serde_json::to_vec(&event).map_err(io::Error::other)?;
        bytes.push(b'\n');
        let mut file = OpenOptions::new()
            .create(true)
            .append(true)
            .open(&self.path)?;
        file.write_all(&bytes)?;
        file.sync_data()?;
        self.next_seq = self.next_seq.saturating_add(1);
        Ok(event)
    }

    pub fn read_all(path: impl AsRef<Path>) -> io::Result<Vec<Event>> {
        let bytes = match fs::read(path) {
            Ok(bytes) => bytes,
            Err(error) if error.kind() == io::ErrorKind::NotFound => return Ok(vec![]),
            Err(error) => return Err(error),
        };
        let mut events = Vec::new();
        for line in bytes.split_inclusive(|byte| *byte == b'\n') {
            if !line.ends_with(b"\n") {
                break;
            }
            match serde_json::from_slice::<Event>(&line[..line.len() - 1]) {
                Ok(event) if event.seq == events.len() as u64 => events.push(event),
                _ => break,
            }
        }
        Ok(events)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn append_reopen_preserves_exact_order_and_payload() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("events.ndjson");
        let expected = serde_json::json!({"text":"exact text", "n":7});
        let mut journal = EventJournal::open(&path).unwrap();
        assert_eq!(journal.append("message", expected.clone()).unwrap().seq, 0);
        drop(journal);
        let mut journal = EventJournal::open(&path).unwrap();
        assert_eq!(
            journal
                .append("tool_call", serde_json::json!({"name":"read"}))
                .unwrap()
                .seq,
            1
        );
        let recovered = EventJournal::read_all(&path).unwrap();
        assert_eq!(recovered.len(), 2);
        assert_eq!(recovered[0].payload, expected);
        assert_eq!(recovered[1].kind, "tool_call");
    }

    #[test]
    fn open_truncates_bad_tail_before_new_appends() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("events.ndjson");
        fs::write(
            &path,
            "{\"seq\":0,\"kind\":\"ok\",\"payload\":null}\n{truncated",
        )
        .unwrap();
        let mut journal = EventJournal::open(&path).unwrap();
        assert_eq!(journal.append("recovered", serde_json::Value::Null).unwrap().seq, 1);
        let events = EventJournal::read_all(&path).unwrap();
        assert_eq!(events.len(), 2);
        assert_eq!(events[1].kind, "recovered");
    }

    #[test]
    fn malformed_middle_record_stops_recovery_without_reordering() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("events.ndjson");
        fs::write(
            &path,
            "{\"seq\":0,\"kind\":\"ok\",\"payload\":null}\nnot-json\n{\"seq\":2,\"kind\":\"later\",\"payload\":null}\n",
        )
        .unwrap();
        assert_eq!(EventJournal::read_all(&path).unwrap().len(), 1);
        let journal = EventJournal::open(&path).unwrap();
        assert_eq!(journal.next_seq, 1);
        assert_eq!(fs::metadata(path).unwrap().len(), 37);
    }
}
