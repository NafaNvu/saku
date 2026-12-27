CREATE TABLE item (
  id          TEXT PRIMARY KEY,
  kind        TEXT NOT NULL CHECK (kind IN ('capture','note','task')),
  pinned      INTEGER NOT NULL DEFAULT 0,
  revision    INTEGER NOT NULL DEFAULT 1,
  created_at  INTEGER NOT NULL,
  updated_at  INTEGER NOT NULL,
  deleted_at  INTEGER
);
CREATE INDEX item_list ON item(kind, deleted_at, pinned DESC, updated_at DESC, id);

CREATE TABLE capture (
  item_id     TEXT PRIMARY KEY REFERENCES item(id) ON DELETE CASCADE,
  content     TEXT NOT NULL,
  type        TEXT NOT NULL,
  source      TEXT NOT NULL,
  sensitive   INTEGER NOT NULL DEFAULT 0,
  expires_at  INTEGER
);
CREATE INDEX capture_content ON capture(content);
CREATE INDEX capture_expiry ON capture(expires_at) WHERE expires_at IS NOT NULL;

CREATE TABLE note (
  item_id     TEXT PRIMARY KEY REFERENCES item(id) ON DELETE CASCADE,
  title       TEXT NOT NULL DEFAULT '',
  body_md     TEXT NOT NULL DEFAULT ''
);

CREATE TABLE task (
  item_id      TEXT PRIMARY KEY REFERENCES item(id) ON DELETE CASCADE,
  title        TEXT NOT NULL,
  details      TEXT NOT NULL DEFAULT '',
  done         INTEGER NOT NULL DEFAULT 0,
  due_at       INTEGER,
  repeat       TEXT NOT NULL DEFAULT 'none' CHECK (repeat IN ('none','daily','weekly','monthly')),
  completed_at INTEGER
);
CREATE INDEX task_due ON task(done, due_at);

CREATE VIRTUAL TABLE search_index USING fts5(
  item_id UNINDEXED, title, body,
  tokenize = 'unicode61 remove_diacritics 2'
);
CREATE TRIGGER capture_ai AFTER INSERT ON capture WHEN new.sensitive = 0 BEGIN
  INSERT INTO search_index(item_id, title, body) VALUES (new.item_id, '', new.content);
END;
CREATE TRIGGER note_ai AFTER INSERT ON note BEGIN
  INSERT INTO search_index(item_id, title, body) VALUES (new.item_id, new.title, new.body_md);
END;
CREATE TRIGGER note_au AFTER UPDATE ON note BEGIN
  UPDATE search_index SET title = new.title, body = new.body_md WHERE item_id = new.item_id;
END;
CREATE TRIGGER task_ai AFTER INSERT ON task BEGIN
  INSERT INTO search_index(item_id, title, body) VALUES (new.item_id, new.title, new.details);
END;
CREATE TRIGGER task_au AFTER UPDATE OF title, details ON task BEGIN
  UPDATE search_index SET title = new.title, body = new.details WHERE item_id = new.item_id;
END;
CREATE TRIGGER item_ad AFTER DELETE ON item BEGIN
  DELETE FROM search_index WHERE item_id = old.id;
END;

CREATE TABLE dashboard_tile (
  tile     TEXT PRIMARY KEY,
  position INTEGER NOT NULL,
  visible  INTEGER NOT NULL DEFAULT 1
);
