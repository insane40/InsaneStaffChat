# InsaneStaffChat 1.2.0

Author: InsaneDevelopment  
Platform: Paper 1.21.4 API, Java 21  
Features: private staff chat, per-staff Discord channel routing and command-attempt logging, PIN registration/login, staff PIN changes and admin resets, global/staff announcements.

## Build

```bash
gradle clean build
```

The output JAR is `build/libs/InsaneStaffChat-1.2.0.jar`.

## Install

1. Build with Java 21 and Gradle.
2. Put the JAR in `plugins/` on a Paper server.
3. Start once to generate `config.yml`, `messages.yml`, `staff-channels.yml`, and `pins.yml`.
4. Configure Discord if desired, then restart.

## Commands

- `/sc` or `/staffchat` — toggle staff chat routing.
- `/sc <message>` or `/staffchat <message>` — send a staff message.
- `/pinchange` — enter the current PIN on the keypad; it is then removed and you are kicked, so a new PIN is registered on next join.
- `/admin announcement global` — guided global announcement.
- `/admin announcement staff` — guided announcement to online players with `staffchat.use`.
- `/adminpin reset <playername>` — reset a player's PIN.
- `/admin staffchat reload` — reload configuration.

Permissions: `staffchat.use` (default OP), `staffchat.admin` (default OP).

## PIN security

`pin-security.enabled` controls the feature. With `require-pin-every-join: true`, staff must enter their PIN on every join. With it false, a previously registered staff member is prompted only when their IP differs from the last successful PIN login. New staff register a six-digit PIN on a 3x3 keypad with digits 1–9; it submits on the sixth digit, and closing it clears a mistake. Button textures are set in `keypad.yml`. PINs are salted PBKDF2-HMAC-SHA256 hashes in `pins.yml`; raw PINs are never stored. Until authentication, movement, chat, commands, block and entity interaction, attacking, item handling and other inventories are blocked, and staff chat is hidden. After `max-attempts` wrong PINs the player is kicked and locked out for `lockout-seconds` (the lockout clears on server restart).

**Proxy limitation:** on Velocity or BungeeCord, proxy commands such as `/server` never reach this plugin, so the PIN cannot block them. Each backend server also keeps its own `pins.yml`.

All staff PINs should be unique and not reused elsewhere. Server administrators with filesystem access can still replace plugin data; keep backups secure.

## Announcements

After either announcement command, enter title, subtitle, action-bar text, and chat message in sequence. Enter `none` to skip an output. Enter `cancel` at any step to abort. All text supports legacy `&` formatting and `&#RRGGBB` hex colors.

## Discord

Discord integration is one-way (Minecraft to Discord). Create channels manually and fill each staff member's `chat-channel-id` and `commands-channel-id` in `staff-channels.yml`. Keep the bot token private. The command logger records command attempts that reach Bukkit's preprocess event; it cannot reliably determine whether arbitrary plugin commands ultimately succeeded. Sensitive authentication and private-message command roots are excluded by default.

## Compatibility note

This project is compiled against Paper API 1.21.4 with Java 21. It has **not** been compiled or tested in this environment (Gradle is unavailable here), and compatibility with later releases including 26.x is not claimed. Test on a staging server before production use. The legacy Bukkit async chat event is used for compatibility with the existing staff-chat listener and may need migration for newer Paper chat APIs.

## Ranks

`{rank}` in `staff-chat.format` and `discord.staff-chat-format` shows the sender's LuckPerms prefix, or the group name if there is no prefix. It is empty without LuckPerms.

## Discord formats

When Discord is enabled, staff members' global chat, staff chat and commands are sent as embeds, using `discord-format.yml`. Set each person's `discord-user-id` in `staff-channels.yml` for the mention. A mention inside an embed does not notify the user. The bot needs View Channel, Send Messages and Embed Links.
