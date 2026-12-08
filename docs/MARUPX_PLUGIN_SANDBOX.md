# MarupX sandbox plugin API

Manifest API 1, JSON import, disabled by default, explicit execution. Latest flavor only uses AndroidX JavaScriptEngine 1.1.1; other builds show unavailable. Offline catalog: seven examples. Safe mode blocks actions. The script runs with a requested 32 MiB heap, 2 second evaluation timeout, 8192-byte return limit and single outstanding sandbox. No Java bridge or raw Telegram API.

Actions: run_js (string result), run_ui (return {title,text,buttons:[{label,event}],state}), run_profile_ui and run_chat_ui (consented read-only snapshot in input.telegram, IDs strings). The latter keep state temporary, not persistent. Up to six event buttons, 2048 characters of state. input.event is open initially. Secret and protected chats excluded. Local cache only. Full entinyGram API, JVM hooks, online catalog, automatic execution and send APIs are not implemented. Android compile and device/security tests pending.
