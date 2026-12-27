# InsaneStaffChat 2.0.0

Staff chat, staff PIN security, announcements and Discord logging for Paper 1.21.4 (Java 21).
LuckPerms and PlaceholderAPI are optional.

Build with `gradle clean shadowJar`. Output: `build/libs/InsaneStaffChat-2.0.0.jar`.

## Commands
`/sc` is the short form of `/staffchat`.

| Command | Permission |
|---|---|
| `/staffchat toggle` | `staffchat.use` |
| `/staff list` | `staffchat.use` |
| `/staffchat pinchange <staff>` | `staffchat.pinchange.other` |
| `/pinchange` | none (`ownpinchange: true`) |
| `/staffchat announcement global` | `staffchat.announcement.global` |
| `/staffchat announcement staff` | `staffchat.announcement.staff` |
| `/staffchat admin chat <enable/disable> <player>` | `staffchatadmin.toggleother` |
| `/staffchat reload` | `staffchat.reload` |

All permissions default to OP. Anyone holding one of them must enter a PIN.

## Notes
- From the console, `pinchange <staff>` resets the PIN.
- `/staff list` covers staff who have joined this server, and shows online status for this server only.
- On a proxy network, install on each backend server.
