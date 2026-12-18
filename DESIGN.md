---
name: NikoTube
description: Dark native Android video browsing and playback for phones and tablets.
colors:
  background: "#0F0F0F"
  navigation: "#000000"
  surface: "#212121"
  surface-raised: "#272727"
  text-primary: "#F1F1F1"
  text-secondary: "#AAAAAA"
  text-inverse: "#0F0F0F"
  accent: "#FF0033"
  link: "#65B8FF"
  player-panel: "#181818"
  sheet-grip: "#666666"
typography:
  title: {fontFamily: sans-serif-medium, fontSize: 16sp, fontWeight: 500}
  watch-title: {fontFamily: sans-serif-condensed, fontSize: 18sp, fontWeight: 700}
  headline: {fontFamily: sans-serif, fontSize: 24sp, fontWeight: 700}
  body: {fontFamily: sans-serif, fontSize: 16sp, fontWeight: 400}
  metadata: {fontFamily: sans-serif, fontSize: 13sp, fontWeight: 400}
  label: {fontFamily: sans-serif, fontSize: 14sp, fontWeight: 400}
  reading: {fontFamily: sans-serif, fontSize: 15sp, fontWeight: 400}
rounded: {thumbnail: 0dp, panel: 12dp, sheet: 16dp, topic: 10dp, action: 28dp}
spacing: {small: 8dp, page: 16dp, section: 24dp}
---

# NikoTube design system

## Overview

Use familiar Android YouTube viewing patterns with NikoTube’s supplied orange-red mark, name, launcher art and dark palette. The native Java and XML views share MobileUi controls. Use the existing presenters and services for account, media and playback state.

## Colors

The executable palette lives in smarttubetv/src/main/res/values/mobile_browse.xml, mobile_watch.xml and mobile.xml. Keep this document and .impeccable/design.json in sync with the semantic resources.

| Role | Android resource | Use |
|---|---|---|
| Background | mobile_background | Pages and space between videos |
| Navigation | mobile_navigation_bottom | Opaque black bottom bar |
| Surface | mobile_surface | Metadata, loading placeholders and dialogs |
| Raised surface | mobile_surface_raised | Topic chips, comment previews and actions |
| Primary text | mobile_text_primary | Titles, selected labels and Subscribe |
| Secondary text | mobile_text_secondary | Creator, dates and supporting information |
| Inverse text | mobile_text_inverse | Text on white controls |
| Accent | mobile_accent | Playback progress, watched portions and active preferences |
| Link | mobile_link | Replies, pagination, URLs and timestamps |
| Player panel | mobile_player_panel | Comments and descriptions beside or below the video |
| Sheet grip | mobile_sheet_grip | Drag handle above bottom sheet headings |

Subscribe changes from white to charcoal when subscribed. Use a translucent black badge over video. Use elevation sparingly for menus, sheets and the floating player.

## Typography and accessibility

Respect Android font scaling. Feed titles use 16sp medium and up to two lines. Keep the creator separate from view and publication information at 13sp. Watch titles use 18sp bold condensed type. Page headings are 24sp, body copy 16sp, comments and descriptions 15sp and controls 14sp. Keep full titles available through accessibility and the description sheet. Let settings labels and descriptions wrap.

Use 24dp icon artwork inside at least 48dp touch targets. Provide action descriptions, visible focus, selected and disabled states and direction-aware spacing. Use a left-to-right media timeline in either layout direction. Whole-shape highlights follow the corners of the pressed, focused or hovered control.

## Navigation and discovery

- Home and Music use a compact branded header with notifications and search. Home topics scroll horizontally and use real service sections. Selected topics have a white fill and dark text.
- MobileNavigationShell shows icons for Home, Music and You in a 56dp bar. Expose their names through accessibility and tooltips. Fill the selected icon or outline the account photo. Slide the bar away as the viewer scrolls down and reveal it on an upward scroll or destination change. Keep it hidden for the keyboard. Reserve only the visible height plus system insets for feeds and the mini-player. Preserve each destination’s visible item and offset.
- Phone thumbnails are still, full width and 16:9. MobileThumbnailView draws watched progress along the lower edge. The title, available creator avatar, statistics and overflow sit below. Reuse the card for recommendations. At 600dp and above, use two columns with 8dp gutters and full-span headers.
- You shows the active profile, account switching or sign-in, horizontal History and Playlists previews, Subscriptions, library destinations and settings. Subscriptions pairs a horizontal channel list with recent uploads and a link to manage subscriptions.
- Search uses a rounded field with back, clear and voice controls. Suggestion rows can run the query or copy it for editing. Preserve the draft separately from the submitted search, filters and result position.
- Channel profiles use the creator’s identity and available imagery. Build content tabs and sorting choices from returned data. Preserve the profile and other tabs while showing search or sorted results.
- Settings use full-width rows with native switches, radio buttons and checkboxes. MobileAlertDialogTheme scopes dark alerts to mobile.
- Keep content visible during pagination. Home loads additional pages silently. Show initial placeholders, useful empty states and recovery actions. Skip excluded pages while continuation tokens advance. Never infer a Short from duration alone.

## Watch and mini-player

Start the full-width video at the safe top edge. Keep the play, previous and next controls centered over the picture. Place the timestamp and fullscreen action above the timeline. Tapping the video toggles controls. Double tapping near either side seeks by the configured interval. Pull above the timeline for fine scrubbing. A hold temporarily sets 2× speed. Pinch in fullscreen to zoom the picture independently of captions and controls.

Place the title, description link, channel and Subscribe beneath the picture. Group reactions in a single pill beside Share, Save and Download. Scroll actions horizontally and keep the three-dot menu fixed at the end. If the reaction count leaves too little space for the Share label, keep its arrow centered in a 48dp target with an accessible name. Show a two-line comment preview when available, followed by chapters and recommendations.

Keep descriptions and comments below the measured player in portrait and beside it in landscape. Leave video gestures available. Use a fixed heading with Back for nested pages, Close for the sheet and a draggable handle in portrait. Use 16dp corners along the exposed edge.

- Show the full title, creator, available statistics and selectable description with active links and timestamps.
- Reuse the first page of comments for the preview. Pair each avatar with a byline, a four-line preview, an expansion control for longer text, a like button and available replies. Keep an expanded comment open in its reply thread. Preserve expanded comments, pagination and scroll position on return.
- Open Share and three-dot menus over a dimmed background. Center them at the bottom with a maximum width of 560dp and let the body scroll independently. Use flat rows with leading icons for menus and circular actions for Copy link, Share, QR code and Embed. Use two columns on narrow screens or with larger text. Start at the beginning unless the viewer selects the displayed timestamp.

Back or a downward swipe on the portrait video minimizes playback. Fullscreen returns to portrait first. Keep PiP separate from these gestures. Transfer the same service-owned player to a 16:9 floating view above the navigation bar or keyboard. Drag to reposition, pinch or double tap to resize, swipe to either edge to hide, and restore with the edge handle. Tapping the picture expands it. Keep pause, play, close, resize and hide available to accessibility services.

## Motion and verification

MobileMotion follows the system animator setting. Use 200ms for entry, 180ms for controls, 220ms for selection feedback and bottom navigation, and 100ms for the fullscreen exit. Allow reversing the navigation motion during a gesture.

Verify 320dp phones, regular phones, tablet grids, RTL, keyboard insets and 100%, 150% and 200% font settings with Android tests and device or emulator captures. Check playback continuity, pagination and restored state. Use real service data for avatars, subscriber counts, comments, badges and tabs. Preserve background audio, notification actions, caption and quality settings, and SponsorBlock preferences.
