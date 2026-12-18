//! Platform-independent foundations for Hopegame. Android-specific capabilities belong
//! behind adapters; this crate deliberately contains no provider keys or Android APIs.
use serde::{Deserialize, Serialize};
use std::{fs::{self, OpenOptions}, io::{self, BufRead, BufReader, Write}, path::Path};

/// A durable event in the session's authoritative, append-only history.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct Event {
    pub seq: u64,
    pub kind: String,
    pub payload: serde_json::Value,
}

/// Append-only newline-delimited event journal. Each event is flushed before append returns.
/// A trailing incomplete record (e.g. power loss) is ignored during recovery.
pub struct EventJournal { path: std::path::PathBuf, next_seq: u64 }

impl EventJournal {
    pub fn open(path: impl AsRef<Path>) -> io::Result<Self> {
        let path = path.as_ref().to_path_buf();
        if let Some(parent) = path.parent() { fs::create_dir_all(parent)?; }
        let next_seq = Self::read_all(&path)?.last().map_or(0, |e| e.seq.saturating_add(1));
        Ok(Self { path, next_seq })
    }
    pub fn append(&mut self, kind: impl Into<String>, payload: serde_json::Value) -> io::Result<Event> {
        let event = Event { seq: self.next_seq, kind: kind.into(), payload };
        let mut bytes = serde_json::to_vec(&event).map_err(io::Error::other)?;
        bytes.push(b'\n');
        let mut file = OpenOptions::new().create(true).append(true).open(&self.path)?;
        file.write_all(&bytes)?;
        file.sync_data()?;
        self.next_seq = self.next_seq.saturating_add(1);
        Ok(event)
    }
    pub fn read_all(path: impl AsRef<Path>) -> io::Result<Vec<Event>> {
        let file = match fs::File::open(path) { Ok(f) => f, Err(e) if e.kind() == io::ErrorKind::NotFound => return Ok(vec![]), Err(e) => return Err(e) };
        let mut events = Vec::new();
        for line in BufReader::new(file).lines() {
            let line = line?;
            match serde_json::from_str::<Event>(&line) { Ok(e) => events.push(e), Err(_) => break }
        }
        Ok(events)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn append_reopen_preserves_exact_order_and_payload() {
        let dir = tempfile::tempdir().unwrap(); let path = dir.path().join("events.ndjson");
        let expected = serde_json::json!({"text":"exact text", "n":7});
        let mut journal = EventJournal::open(&path).unwrap();
        assert_eq!(journal.append("message", expected.clone()).unwrap().seq, 0);
        drop(journal);
        let mut journal = EventJournal::open(&path).unwrap();
        assert_eq!(journal.append("tool_call", serde_json::json!({"name":"read"})).unwrap().seq, 1);
        let recovered = EventJournal::read_all(&path).unwrap();
        assert_eq!(recovered.len(), 2);
        assert_eq!(recovered[0].payload, expected);
        assert_eq!(recovered[1].kind, "tool_call");
    }
    #[test]
    fn recovery_ignores_truncated_tail() {
        let dir = tempfile::tempdir().unwrap(); let path = dir.path().join("events.ndjson");
        fs::write(&path, "{\"seq\":0,\"kind\":\"ok\",\"payload\":null}\n{truncated").unwrap();
        assert_eq!(EventJournal::read_all(&path).unwrap().len(), 1);
    }
}
