# MarupX Plugin API 1 (experimental)

Open MarupX Settings > Plugin Center. Paste a JSON manifest or edit the built-in example.
Review the permission, install (disabled by default), enable, then press the action button.
Remove a plugin to replace its ID. Preferences and installed plugins are stored locally.

Example:
```json
{"api":1,"id":"hello","name":"Hello","button":"Show greeting","action":"show_text","text":"Hello MarupX!"}
```

Allowed actions: show_text, toggle_silent_send, toggle_reaction_shortcut. Preference changes require confirmation and use existing MarupX preferences. No scripts, network, Telegram data, or session access. No automatic execution. Not compatible with entinyGram JavaScript plugins. Import currently uses pasted JSON, not a file picker. Maximum 32 plugins and 8192 characters per manifest. Android build and device validation required.
