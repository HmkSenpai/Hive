package com.example.hive.server.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Gestionnaire de la connexion SQLite et initialisation du schéma Hive.
 */
public class Database implements AutoCloseable {

    private final Connection connection;
    private final ReentrantLock lock = new ReentrantLock(true);

    public Database(Path dbPath) throws SQLException, IOException {
        if (dbPath.getParent() != null) {
            Files.createDirectories(dbPath.getParent());
        }
        String url = "jdbc:sqlite:" + dbPath.toAbsolutePath();
        this.connection = DriverManager.getConnection(url);
        initPragmas();
        initSchema();
    }

    private void initPragmas() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA journal_mode = WAL");
            st.execute("PRAGMA synchronous = NORMAL");
            st.execute("PRAGMA foreign_keys = ON");
            st.execute("PRAGMA busy_timeout = 5000");
        }
    }

    private void initSchema() throws SQLException {
        String[] statements = {
            """
            CREATE TABLE IF NOT EXISTS filieres (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                code TEXT NOT NULL UNIQUE
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS salles (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                code TEXT NOT NULL UNIQUE,
                filiere_id INTEGER NOT NULL REFERENCES filieres(id),
                niveau TEXT NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                matricule TEXT NOT NULL UNIQUE,
                nom TEXT NOT NULL,
                prenom TEXT NOT NULL,
                role TEXT NOT NULL DEFAULT 'STUDENT',
                salle_id INTEGER REFERENCES salles(id),
                filiere_id INTEGER REFERENCES filieres(id),
                password_hash TEXT,
                activated INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS sessions (
                token TEXT PRIMARY KEY,
                user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                device_id TEXT,
                last_active_at INTEGER NOT NULL,
                expires_at INTEGER NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS groups (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                kind TEXT NOT NULL,
                salle_id INTEGER UNIQUE REFERENCES salles(id),
                direct_key TEXT UNIQUE,
                created_by INTEGER REFERENCES users(id),
                created_at INTEGER NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS group_members (
                group_id INTEGER NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
                user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                joined_at INTEGER NOT NULL,
                PRIMARY KEY (group_id, user_id)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS files (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                uploader_id INTEGER NOT NULL REFERENCES users(id),
                original_name TEXT NOT NULL,
                stored_name TEXT NOT NULL,
                mime TEXT NOT NULL,
                size INTEGER NOT NULL,
                duration_ms INTEGER,
                created_at INTEGER NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                client_id TEXT NOT NULL,
                group_id INTEGER NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
                sender_id INTEGER NOT NULL REFERENCES users(id),
                kind TEXT NOT NULL,
                body TEXT,
                sent_at INTEGER NOT NULL,
                UNIQUE (sender_id, client_id)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS message_attachments (
                message_id INTEGER NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
                file_id INTEGER NOT NULL REFERENCES files(id),
                position INTEGER NOT NULL,
                PRIMARY KEY (message_id, file_id)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS read_receipts (
                group_id INTEGER NOT NULL REFERENCES groups(id) ON DELETE CASCADE,
                user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                up_to_id INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY (group_id, user_id)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS feed_posts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                source TEXT NOT NULL,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                author_id INTEGER REFERENCES users(id),
                author_label TEXT NOT NULL,
                target_scope TEXT NOT NULL,
                target_id INTEGER,
                pinned INTEGER NOT NULL DEFAULT 0,
                urgent INTEGER NOT NULL DEFAULT 0,
                published_at INTEGER NOT NULL,
                url TEXT UNIQUE,
                deleted INTEGER NOT NULL DEFAULT 0
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS feed_attachments (
                post_id INTEGER NOT NULL REFERENCES feed_posts(id) ON DELETE CASCADE,
                file_id INTEGER NOT NULL REFERENCES files(id),
                position INTEGER NOT NULL,
                PRIMARY KEY (post_id, file_id)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS feed_acks (
                post_id INTEGER NOT NULL REFERENCES feed_posts(id) ON DELETE CASCADE,
                user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                acked_at INTEGER NOT NULL,
                PRIMARY KEY (post_id, user_id)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS user_seq_counters (
                user_id INTEGER PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
                last_seq INTEGER NOT NULL DEFAULT 0
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS user_events (
                user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                seq INTEGER NOT NULL,
                type TEXT NOT NULL,
                payload_json TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                PRIMARY KEY (user_id, seq)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS audit_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                actor_id INTEGER,
                action TEXT NOT NULL,
                details TEXT,
                created_at INTEGER NOT NULL
            )
            """,
            "CREATE INDEX IF NOT EXISTS idx_messages_group_id ON messages(group_id, id)",
            "CREATE INDEX IF NOT EXISTS idx_group_members_user ON group_members(user_id)",
            "CREATE INDEX IF NOT EXISTS idx_feed_posts_published ON feed_posts(deleted, published_at DESC)"
        };

        lock.lock();
        try (Statement st = connection.createStatement()) {
            for (String sql : statements) {
                st.execute(sql);
            }
        } finally {
            lock.unlock();
        }
    }

    @FunctionalInterface
    public interface SqlWork<T> {
        T execute(Connection conn) throws SQLException;
    }

    public <T> T query(SqlWork<T> work) throws SQLException {
        lock.lock();
        try {
            return work.execute(connection);
        } finally {
            lock.unlock();
        }
    }

    public <T> T inTransaction(SqlWork<T> work) throws SQLException {
        lock.lock();
        boolean prevAutoCommit = connection.getAutoCommit();
        try {
            connection.setAutoCommit(false);
            T result = work.execute(connection);
            connection.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            try {
                connection.rollback();
            } catch (SQLException suppressed) {
                e.addSuppressed(suppressed);
            }
            throw e;
        } finally {
            try {
                connection.setAutoCommit(prevAutoCommit);
            } catch (SQLException ignored) {
            }
            lock.unlock();
        }
    }

    @Override
    public void close() throws SQLException {
        lock.lock();
        try {
            if (!connection.isClosed()) {
                connection.close();
            }
        } finally {
            lock.unlock();
        }
    }
}
