# Experimental entinyGram adapter

Use Python 3.9+: python3 convert.py example.inu.js -o example.json. Review the source and paste the resulting JSON into the MarupX Plugin Center, install disabled, explicitly enable and run. The converter does not execute the plugin on the host. Unknown plugin files must not be executed directly.

Limited synchronous, replay-based Android API 1 support: settingsPage, registerSettings, openPage, header/separator, buttons, check, select, slider, local storage, global actions in the plugin root, and paged controls. No native Telegram context actions or JVM hooks, async callbacks, network, file access or raw RPC. Selection and slider are button-based approximations. No automatic import or execution. This is an independent compatibility subset, not full compatibility. References: https://entiny.tech/docs/introduction and https://entiny.tech/docs/ui. Android/device tests remain pending.
