# Per-world intro history

The intro is recorded only after the full camera sequence completes. Single-player saves are identified by their normalized save-root path. Remote servers are identified by the connected server address. The stored value is a stable UUID derived from that key, so the local config file does not expose world names or server addresses.

If the client disconnects before the intro completes, the world is not marked as seen and the intro may play on the next entry. If history cannot be read, the mod safely treats the world as unseen; if writing fails, the current session still completes normally.

The history is client-local. It does not synchronize between computers or Minecraft installations.
