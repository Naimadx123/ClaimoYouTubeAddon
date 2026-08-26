# ClaimoYouTubeAddon

A [Claimo](https://claimo.vao.zone) addon that adds YouTube requirements to voucher codes.
Players link their YouTube channel once, and after that a code can require things like being
subscribed to your channel, commenting under a video, or liking it.

It can check subscriptions and comments through the YouTube Data API with your own key, or run
fully on staff approval when you would rather not touch Google Cloud.

## Requirements

- Claimo installed on the server. This is an addon and will not load without it.
- A Paper server on 1.21 or newer. The link dialog needs 1.21.7 or newer, older servers fall back
  to a chat message.
- Optionally a YouTube Data API v3 key. Without one the addon runs in manual mode.

## Requirement types

Use these `type` values inside a voucher's `requirements` list. All three take one option, `target`.

| Type | What it checks | `target` |
| --- | --- | --- |
| `youtube_subscribe` | The player is subscribed to a channel | channel URL, `@handle`, or `UC…` id |
| `youtube_comment` | The player commented under a video | watch URL, `youtu.be`/shorts URL, or video id |
| `youtube_like` | The player liked a video | watch URL, `youtu.be`/shorts URL, or video id |

What the API can and cannot do:

- `youtube_comment` is checked in full. The addon scans the video's comments, newest first, for the
  player's channel. How deep it goes is set by `verifier.comment-max-pages` (100 comments a page).
- `youtube_subscribe` is checked through the API, but only when the player's subscriptions are
  public. Private subscriptions fall back to manual approval.
- `youtube_like` always falls back to manual approval. YouTube has no public endpoint that says who
  liked a video.
- Any API error, quota or network, also falls back to manual approval, so a hiccup never hands out
  a reward by accident.

On servers running the in game code creator, these types also show up there with an input field,
so you can build them without editing files.

## Setup

1. Drop the addon jar in `plugins/` next to Claimo and start the server once so the config is
   written.
2. Open `plugins/ClaimoYouTubeAddon/config.yml` and pick a verifier under `verifier.type`:
   `api`, `manual`, or blank to pick `api` when a key is set and `manual` otherwise.
3. For `api`, create a project in the [Google Cloud console](https://console.cloud.google.com),
   enable *YouTube Data API v3*, create an API key, and paste it into `verifier.api-key`.
4. Restart, or run `/youtube reload`.

## Linking a channel

1. A player runs `/youtube link <@handle or channel URL>` and gets a short code.
2. On 1.21.7 and newer a dialog opens with a copy button. Older servers get the same code in chat.
3. They paste the code anywhere in their channel description and run `/youtube verify`.
4. In `api` mode the addon reads the description and verifies the channel by itself. In `manual`
   mode an admin confirms it with `/youtube set <player> <channel>`, unless
   `verifier.manual.auto-verify-ownership` is on, which trusts the player instead.

Ownership only matters while `verifier.require-verified-ownership` is `true`, which is the default.
Turn it off and a linked but unverified channel already counts. Players can unlink at any time with
`/youtube unlink` and see their channel with `/youtube list`.

## Manual approval

Anything the API cannot answer is settled by staff:

```
/youtube approve <player> <subscribe|comment|like> <target>
/youtube revoke  <player> <subscribe|comment|like> <target>
```

The target has to be the same one the voucher uses, but the comparison ignores case, `http://`,
`https://`, `www.`, and a trailing slash.

## Using it in a voucher

Add the requirements to a voucher file in `plugins/Claimo/vouchers/`. Example:

```yaml
cmd: "lp user %player% parent addtemp vip 7d"
console: true
requirements:
  - type: youtube_subscribe
    target: "@MyChannel"
  - type: youtube_comment
    target: "https://youtu.be/dQw4w9WgXcQ"
  - type: youtube_like
    target: "dQw4w9WgXcQ"
```

The checklist line shown to the player is a clickable link straight to the channel or video, so
nobody has to copy an id by hand.

## Storage

Links and approvals are saved through one storage layer. Pick the backend in `config.yml` under
`storage.type`:

- `yaml` writes to `links.yml`. No setup, single server.
- `sqlite` writes to `links.db`. No setup, single server.
- `mysql`, `mariadb`, `postgresql` use a shared database, which is useful across a network.

The SQL drivers are downloaded by the server at first start, so the first launch needs an internet
connection. Changing the storage type needs a restart.

## Placeholders

The addon registers a `claimoyt` expansion for PlaceholderAPI and, when MiniPlaceholders is
installed, the same values as MiniMessage tags. Both are optional: without those plugins nothing is
registered and the addon works as before.

| PlaceholderAPI | MiniPlaceholders | What it returns |
| --- | --- | --- |
| `%claimoyt_linked%` | `<claimoyt_linked>` | Whether the player linked a channel |
| `%claimoyt_verified%` | `<claimoyt_verified>` | Whether that channel is verified |
| `%claimoyt_handle%` | `<claimoyt_handle>` | What they typed when linking, empty when not linked |
| `%claimoyt_channel_id%` | `<claimoyt_channel_id>` | The `UC…` id of their channel |
| `%claimoyt_channel_url%` | `<claimoyt_channel_url>` | A link to their channel |
| `%claimoyt_status%` | `<claimoyt_status>` | `(verified)`, `(pending)` or `(not linked)` |
| `%claimoyt_verifier%` | `<claimoyt_verifier>` | The active verifier, `api` or `manual` |

The boolean ones return the text set in `config.yml` under `placeholders`, so `true` and `false` can
be swapped for anything, icons included. The `status` text itself comes from the `cmd-status-*`
lines in `messages.yml`, stripped of colours since a placeholder returns plain text.

The linked channel is cached for a few seconds so a scoreboard refreshing every tick never touches
the database. A fresh link, verify or unlink shows up within that window.

## Commands and permissions

| Command | Permission | Description |
| --- | --- | --- |
| `/youtube link <channel>` | `claimoyt.use` | Get a code to link your channel |
| `/youtube verify` | `claimoyt.use` | Check the code and mark your channel verified |
| `/youtube unlink` | `claimoyt.use` | Remove your link |
| `/youtube list` | `claimoyt.use` | Show your linked channel |
| `/youtube set <player> <channel>` | `claimoyt.admin` | Link a player by hand, already verified |
| `/youtube approve <player> <action> <target>` | `claimoyt.admin` | Approve an interaction |
| `/youtube revoke <player> <action> <target>` | `claimoyt.admin` | Take that approval back |
| `/youtube reload` | `claimoyt.admin` | Reload the config and messages |

`claimoyt.use` defaults to everyone, `claimoyt.admin` to operators. The command also answers to
`/yt` and `/cyt`.

Changes to the storage type need a full restart. The verifier, the API key and every message apply
on reload.

## Building

```bash
./gradlew build
```

The build produces `build/libs/ClaimoYouTubeAddon-v<version>.jar`. That is the file to install.

The addon compiles against `claimo-api`, which comes from the vao repository. Nothing is shaded
into the jar: the Kotlin runtime comes from Claimo, and HikariCP together with the SQL drivers are
declared as plugin libraries and pulled in by the server at first start.

## Notes

- One channel per player. Linking again replaces the old channel and drops its verified state.
- The verification code lives in the channel description, not in a video or a comment. Players can
  remove it once `/youtube verify` succeeded.
- A comment scan is capped by `verifier.comment-max-pages`. On a video with a lot of comments an
  older comment can fall outside that window, and then manual approval is the way through.
- Every check runs off the main thread, so a slow YouTube response never holds up the server.
