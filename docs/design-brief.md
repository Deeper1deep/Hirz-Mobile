
# HIRZ — Complete Product Design & Jetpack Compose Implementation Brief

**Document purpose:** Definitive visual and interaction specification for implementing Hirz in Jetpack Compose.

**Product:** Hirz (حِرز)
**Primary language:** Arabic (Egyptian Arabic copy already exists in the project)
**Secondary language:** English
**Platform:** Android
**Design direction:** Quiet Protection — private, restrained, precise, dependable.

## Source and scope rules

This brief is grounded in the supplied Hirz ZIP, including its Kotlin screens and components, `strings.xml`, Arabic `values-ar/strings.xml`, bundled fonts, navigation, and current theme.

There are two categories of specification:

- **Existing product content:** Screens, settings, behaviours, and Arabic strings present in the supplied source.

- **Required design extensions:** Screens and controls requested for the new design but not currently implemented in the ZIP. These are specified below as product requirements, not as claims about existing functionality.

The supplied source currently has a dark-only theme. The light palette, app detail screen, separate add-apps flow, dedicated trusted Wi-Fi and trusted-place screens, recovery-code flow, lock-screen customisation, and selectable themes are new requirements in this brief.

All dimensions below use Android `dp` for layout and `sp` for typography. Do not translate these values into fixed physical pixels: Android density scaling must determine the actual pixel size.

# 1. What “professional” means for Hirz

## 1.1 Product character

Hirz is a privacy and app-locking utility. Its interface must communicate:

1. **Trust:** The user should understand what is protected and what is not.

2. **Calm:** The interface should never feel like an alarm dashboard or a security control room.

3. **Precision:** Every switch, status, permission, and rule must clearly describe its effect.

4. **Discretion:** The visual language should be quiet enough to feel appropriate for an app whose purpose is privacy.

5. **Control:** The user should always understand how to change or reverse a setting.

6. **Honesty:** Never show a successful protection state when the required Android permission or service is not active.

The product should feel like a carefully designed system utility, not a social app, a game, or a generic Material 3 template.

## 1.2 Visual principles

- Use a near-black, slightly green-tinted background in dark mode.

- Use one restrained green accent for active and successful states.

- Use large typography sparingly. A large number on the dashboard is appropriate; large headings on every screen are not.

- Use grouped surfaces to organise related settings.

- Use thin, low-contrast separators inside grouped surfaces.

- Use consistent 26dp horizontal screen margins.

- Use consistent 44dp app icons and leading tiles.

- Use consistent 24dp card radii.

- Keep the main navigation visually quiet.

- Use real installed-app icons wherever an app is represented.

- Prefer text labels over unexplained icons.

- Use the bundled IBM Plex Sans Arabic font for both Arabic and English UI text.

## 1.3 Anti-patterns to avoid

Do not use:

- Bright green backgrounds, neon glow, or green gradients behind every component.

- Multiple competing accent colours.

- Blue as a default action colour.

- Excessive glassmorphism, blur, transparency, or floating cards.

- Thick borders around every card.

- Large drop shadows that make the interface look like stacked material sheets.

- Rounded pills for every control.

- Oversized icons or emoji in place of a consistent icon system.

- Different corner radii on visually related components.

- Decorative charts without meaningful data.

- Security scores, threat meters, or fake protection percentages.

- Fake activity entries or fabricated permission states.

- Empty cards that take up space without communicating anything.

- A toggle that changes appearance before the underlying operation succeeds.

- Error messages that are green.

- Red error states that remain visible after the user corrects the problem.

- Arbitrary animations, bouncing controls, or continuous pulsing.

- Unexplained English strings inside the Arabic interface.

- A light theme that is merely a colour-inverted dark theme without adequate contrast testing.

- A screen that looks enabled when its Android service is actually disabled.

**Important:** The green accent represents an active or successful state. It must not become the default colour for all buttons, icons, text, and decorative elements.

# 2. Design system

## 2.1 Typography

Use the four bundled font files:

- `ibm_plex_sans_arabic_light.ttf`

- `ibm_plex_sans_arabic_regular.ttf`

- `ibm_plex_sans_arabic_medium.ttf`

- `ibm_plex_sans_arabic_semibold.ttf`

Define one `FontFamily` and map its weights as follows:

| Weight | Compose weight | Font file |
| --- | --- | --- |
| Light | FontWeight.Light | IBM Plex Sans Arabic Light |
| Regular | FontWeight.Normal | IBM Plex Sans Arabic Regular |
| Medium | FontWeight.Medium | IBM Plex Sans Arabic Medium |
| SemiBold | FontWeight.SemiBold | IBM Plex Sans Arabic SemiBold |

Do not use a system fallback for Arabic when the bundled font is available.

### Type scale

| Token | Size | Weight | Line height | Usage |
| --- | --- | --- | --- | --- |
| displayLarge | 34sp | SemiBold | 44sp | Onboarding headline, rare hero heading |
| displayMedium | 30sp | SemiBold | 40sp | Main screen title when no hero number is present |
| titleLarge | 23sp | SemiBold | 32sp | PIN heading, major card heading |
| titleMedium | 16sp | Medium | 24sp | List-row title, dialog title, setting title |
| bodyLarge | 16sp | Regular | 26sp | Primary explanatory copy |
| bodyMedium | 13sp | Regular | 21sp | Subtitles, descriptions, helper copy |
| bodySmall | 12sp | Regular | 18sp | Secondary metadata, timestamps, footnotes |
| labelLarge | 13sp | Medium | 18sp | Button labels, switch values |
| labelMedium | 12sp | Medium | 16sp | Section headers, filter labels |
| labelSmall | 11sp | Medium | 15sp | Bottom navigation labels, compact metadata |

### Typography rules

- Use `displayLarge` only when a screen needs a strong opening statement.

- Dashboard protected-app count: **68sp, Light, 72sp line height**, matching the existing source treatment.

- Do not use 34sp text for ordinary page titles.

- Use Medium for setting labels and list-row titles.

- Use Regular for explanatory text.

- Use SemiBold only for primary headings and prominent action labels.

- Arabic text must retain natural shaping and ligatures.

- Never manually insert spaces between Arabic letters.

- Use tabular numerals for counters and time values where possible.

- Avoid manually applying negative letter spacing to Arabic text. Existing negative tracking values should only be retained where they do not damage Arabic shaping.

## 2.2 Spacing scale

Use an 8dp-based spacing system, with 2dp and 6dp available for fine adjustments.

| Token | Value | Usage |
| --- | --- | --- |
| space2 | 2dp | Optical adjustment |
| space4 | 4dp | Tight icon/text alignment |
| space6 | 6dp | Compact label separation |
| space8 | 8dp | Standard small gap |
| space10 | 10dp | Fine component spacing |
| space12 | 12dp | Compact row gap |
| space14 | 14dp | Icon-to-text gap |
| space16 | 16dp | Standard component separation |
| space18 | 18dp | Search and keypad spacing |
| space20 | 20dp | Standard content inset |
| space24 | 24dp | Card and section spacing |
| space26 | 26dp | Main horizontal screen margin |
| space28 | 28dp | Large component separation |
| space32 | 32dp | Major vertical separation |
| space34 | 34dp | Screen-header top spacing |
| space38 | 38dp | Dashboard hero separation |
| space44 | 44dp | Large control or icon size |
| space48 | 48dp | Large section separation |
| space60 | 60dp | Lock/setup screen spacing |

### Screen insets

- Standard horizontal content inset: **26dp**.

- PIN and onboarding horizontal inset: **30dp**.

- Grouped card outer inset: **26dp**.

- App-row horizontal inset: **26dp**.

- Standard screen top inset before the page header: **20dp**.

- Header title to subtitle: **8dp**.

- Section header top spacing: **26dp**.

- Section header bottom spacing: **10dp**.

- Bottom navigation reserved height: **92dp**.

- Scroll content bottom padding: **120dp**, so the last item does not sit beneath the navigation.

Use `WindowInsets.safeDrawing` and system-bar insets. The 92dp navigation area is the app's own navigation region and does not include the system navigation bar.

## 2.3 Colour tokens

### Dark theme

The dark palette retains the actual source palette as its foundation.

| Token | Hex | Usage |
| --- | --- | --- |
| background | #07090A | Main screen background |
| backgroundTop | #0A0E0D | Top of background gradient |
| backgroundDeep | #060808 | Bottom of background gradient |
| surface | #101615 | Standard surface |
| surfaceHigh | #161D1B | Elevated or selected surface |
| primary | #34D399 | Active state, success, selected navigation |
| primaryDeep | #0B3B2E | Accent container |
| textPrimary | #ECF1EF | Primary text |
| textSoft | #CBD7D2 | Secondary prominent text |
| textDim | #8E9B95 | Descriptions and supporting text |
| textMuted | #6C7974 | Secondary metadata |
| textFaint | #5F6C67 | Quiet labels and inactive navigation |
| hairline | #1BFFFFFF | Subtle separators; use as low-opacity white |
| whiteLow | #14FFFFFF | Quiet input and control backgrounds |
| warning | #F0B429 | Warning state |
| danger | #E5484D | Error and destructive state |
| onPrimary | #08120E | Text on primary green |
| buttonText | #0A0E0D | Text on light primary button |

`hairline` and `whiteLow` are translucent white values, not opaque hex colours. Preserve their alpha channels.

### Light theme

The source does not contain a light palette. Implement the following as a new, explicitly supported theme.

| Token | Hex | Usage |
| --- | --- | --- |
| background | #F5F7F6 | Main background |
| backgroundTop | #FFFFFF | Top background |
| backgroundDeep | #EEF2F0 | Bottom background |
| surface | #FFFFFF | Standard card |
| surfaceHigh | #EDF3F0 | Selected/elevated surface |
| primary | #087F5B | Active and success state |
| primaryDeep | #D7F3E8 | Accent container |
| textPrimary | #17211D | Main text |
| textSoft | #34443C | Secondary prominent text |
| textDim | #596960 | Descriptions |
| textMuted | #738178 | Metadata |
| textFaint | #89958E | Inactive labels |
| hairline | #16000000 | Subtle separator |
| whiteLow | #08000000 | Quiet control background |
| warning | #9A6500 | Warning |
| danger | #C8333B | Error |
| onPrimary | #FFFFFF | Text on green |

### Colour usage rules

- Green is reserved for active, selected, granted, or successful states.

- Red is reserved for errors and destructive actions.

- Amber is reserved for warnings.

- Inactive icons use `textFaint`.

- Do not use green for ordinary descriptive text.

- Do not use danger red as a permanent decorative colour.

- In light mode, use the same semantic roles, not the same raw colour values.

## 2.4 Backgrounds and surfaces

### Screen background

Dark mode:

- Vertical gradient from `#0A0E0D` to `#07090A` to `#060808`.

- Add a restrained green top glow over the first 360dp.

- The top glow must be nearly imperceptible.

- Do not add a separate glow behind each card.

Light mode:

- Vertical gradient from `#FFFFFF` to `#F5F7F6`.

- No green glow.

### Cards

- Standard radius: **24dp**.

- Background: `surface`.

- No visible full-card border.

- Dark theme: subtle vertical translucent white gradient.

- Light theme: opaque white surface.

- Optional elevation: **2dp** maximum.

- Do not combine a strong shadow and a visible border.

### Nested surfaces

- Small nested tile radius: **12dp**.

- Standard input radius: **18dp**.

- Compact button radius: **14dp**.

- Primary button radius: **20dp**.

- Dialog radius: **24dp**.

- Bottom sheet top corners: **28dp**.

### Separators

- Height: **1dp**.

- Dark: white at approximately 4–5% opacity.

- Light: black at approximately 8–9% opacity.

- Use only between rows within a grouped surface.

- Do not draw separators around every card.

## 2.5 Icon system

Use a single consistent outline icon family, preferably Material Symbols Rounded or a consistent Lucide-derived set.

Do not mix filled, outlined, and hand-drawn icons in the same component family.

| Context | Size | Stroke |
| --- | --- | --- |
| Bottom navigation | 21dp | 1.8dp |
| List leading icon | 22dp | 1.8dp |
| App action icon | 20dp | 1.8dp |
| Search icon | 18dp | 1.8dp |
| Dialog icon | 24dp | 1.8dp |
| Empty state icon | 32dp | 1.8dp |
| Large lock/fingerprint icon | 28–32dp | 1.8dp |

- Icon containers: 44dp × 44dp.

- App icons: 44dp × 44dp with 13dp radius.

- Icon and label centre alignment: vertical centre.

- Icon-to-label gap in list rows: 14dp.

- Do not use text characters such as `‹` as production navigation icons. Use a real directional icon.

## 2.6 Motion

Motion must feel deliberate and quiet.

| Motion | Duration | Easing |
| --- | --- | --- |
| Press feedback | 90ms | Linear out |
| Toggle state | 160ms | FastOutSlowIn |
| Tab selection | 180ms | FastOutSlowIn |
| Screen transition | 220ms | Standard |
| Dialog enter/exit | 200ms | Standard |
| Bottom sheet enter/exit | 260ms | Standard |
| Snackbar enter/exit | 180ms | Standard |
| PIN error shake | 260ms | EaseInOut |
| PIN dot fill | 120ms | FastOutSlowIn |
| Wallpaper blur preview update | 120ms | Linear |
| Theme transition | 180ms | FastOutSlowIn |

### Animate

- Toggle thumb movement.

- Active navigation icon/label colour.

- PIN dot filling.

- Error feedback on incorrect PIN.

- Dialog and bottom-sheet presentation.

- Selection state in app lists.

- Wallpaper preview settings.

### Do not animate

- The screen background continuously.

- A green glow continuously.

- Dashboard numbers counting up on every recomposition.

- List rows independently while scrolling.

- Every icon on screen.

- A lock screen keypad with bouncing or spring effects.

- Permission states before Android confirms the permission.

- Security-related state changes before the underlying operation succeeds.

Respect Android's system animation scale and reduced-motion settings.

# 3. Components

## 3.1 App bar

**Height:** 64dp, excluding status-bar inset.

Structure:

- Back button: 40dp touch target.

- Back icon: 22dp.

- Title: `titleLarge` or `titleMedium`, depending on title length.

- Optional trailing action: 40dp touch target.

- Horizontal padding: 20dp.

- Title aligned to the logical start.

- No visible bottom border unless the page has a fixed scrolling header.

The dashboard and main tabs do not need a conventional back app bar.

## 3.2 Section header

Used above grouped settings and lists.

- Horizontal padding: 26dp.

- Top spacing: 26dp.

- Bottom spacing: 10dp.

- Font: 12sp Medium.

- Line height: 16sp.

- Colour: `textFaint`.

- Text alignment: logical start.

- No icon by default.

## 3.3 List row

**Minimum height:** 72dp for one-line rows; 84dp for title plus subtitle.

- Horizontal padding: 20dp inside a card.

- Vertical padding: 15dp.

- Leading icon container: 44dp.

- Gap between leading icon and text: 14dp.

- Text column: weight 1.

- Gap between text and trailing content: 12dp.

- Title: 16sp Medium, 24sp line height.

- Subtitle: 13sp Regular, 21sp line height.

- Subtitle top gap: 3dp.

- Trailing content aligned to vertical centre.

- Separator: 1dp between rows.

The entire row must be clickable when it represents navigation or a single action. A nested switch or button must retain its own independent click target.

## 3.4 Toggle

Use a custom Hirz switch.

- Track: 44dp × 27dp.

- Track radius: 14dp.

- Thumb: 21dp circle.

- Thumb inset: 3dp.

- Off track: `whiteLow`.

- On track: primary green at 80% opacity.

- Off thumb: `#8C9994`.

- On thumb: `#08120E`.

- Animation: 160ms.

- Minimum touch target: 48dp × 48dp.

The thumb position must follow the reading direction:

- Arabic RTL: on thumb at the left.

- English LTR: on thumb at the right.

A toggle must not be purely decorative. It must update a real setting or be visibly disabled.

## 3.5 Segmented control

New component for choosing between a small number of mutually exclusive options.

- Height: 44dp.

- Radius: 14dp.

- Outer background: `surfaceHigh`.

- Selected background: `surface`.

- Selected label: `textPrimary`.

- Unselected label: `textMuted`.

- Label: 12sp Medium.

- Horizontal item padding: 12dp.

- Selection animation: 160ms.

- Use for theme selection, filter modes, and other mutually exclusive settings.

Do not use it for more than four options.

## 3.6 Chip

- Height: 32dp.

- Horizontal padding: 12dp.

- Radius: 16dp.

- Label: 12sp Medium.

- Selected: primary container with primary text.

- Unselected: quiet surface with muted text.

- Optional leading icon: 14dp.

- Gap between icon and label: 6dp.

Use chips for app filters and schedule-day selection.

## 3.7 Buttons

### Primary button

- Height: 54dp.

- Width: full available width unless used in a dialog.

- Radius: 20dp.

- Background: light neutral gradient in dark mode; primary green in light mode only if contrast is adequate.

- Text: 16sp SemiBold.

- Text colour in dark mode: `#0A0E0D`.

- Press feedback: 90ms.

- Horizontal padding: 20dp.

The existing onboarding action is labelled **«ابدأ»**.

### Secondary button

- Height: 38dp.

- Horizontal padding: 16dp.

- Radius: 14dp.

- Background: low-opacity surface gradient.

- Text: 13sp Medium.

- Text colour: `textPrimary`.

Use for actions such as «منح», «إزالة», and «وثّق الشبكة اللي أنا عليها».

### Destructive button

- Height: 44dp minimum.

- Radius: 14dp.

- Background: transparent or danger container.

- Text: danger colour.

- Confirmation required for irreversible actions.

## 3.8 Text field

- Standard height: 52dp.

- Radius: 18dp.

- Horizontal padding: 18dp.

- Background: `whiteLow` in dark mode; `surfaceHigh` in light mode.

- Text: 16sp Regular.

- Hint: 16sp Regular, `textFaint`.

- Cursor: primary.

- Focus indicator: 1dp primary outline.

- Error indicator: 1dp danger outline.

- Single-line unless the field is explicitly a multiline note.

Search fields must support clear and empty states.

## 3.9 Dialog

- Maximum width: 360dp.

- Width: screen width minus 40dp.

- Radius: 24dp.

- Background: `surfaceHigh`.

- Padding: 24dp.

- Title: 23sp SemiBold, 32sp line height.

- Body: 13sp Regular, 21sp line height.

- Button gap: 12dp.

- Button height: 44dp.

- Scrim: black at 56% opacity in dark mode.

Use dialogs for confirmation, destructive actions, and short decisions. Do not use them for long settings forms.

## 3.10 Bottom sheet

- Top corner radius: 28dp.

- Background: `surface`.

- Horizontal padding: 24dp.

- Top padding: 16dp.

- Handle: 36dp × 4dp, centred, radius 2dp.

- Title: 23sp SemiBold.

- Body: 13sp Regular.

- Minimum action height: 48dp.

- Scrim: black at 56% opacity.

Use a bottom sheet for app details, adding a trusted network, selecting a wallpaper, and other short contextual workflows.

## 3.11 Empty state

- Vertical padding: 34dp.

- Horizontal padding: 26dp.

- Optional icon: 32dp.

- Title: 16sp Medium, centred.

- Body: 13sp Regular, centred.

- Gap between title and body: 8dp.

- No decorative illustration by default.

Existing empty-state copy must be preserved where applicable.

## 3.12 Snackbar

- Minimum height: 48dp.

- Maximum width: screen width minus 32dp.

- Radius: 14dp.

- Background: `surfaceHigh`.

- Text: 13sp Medium.

- Text colour: `textPrimary`.

- Horizontal padding: 16dp.

- Duration: 3 seconds for ordinary confirmation; 5 seconds for actionable feedback.

- Destructive confirmation must not rely on a disappearing snackbar.

# 4. Screen-by-screen specification

## 4.1 Lock screen

**Status:** Existing screen in `LockActivity.kt`. The new visual treatment and customisation controls below extend it.

The lock screen is the most important screen in Hirz. It must be instantly understandable and must not resemble a normal app page.

### Layout

- Full-screen background.

- No bottom navigation.

- No standard app bar.

- Content centred horizontally.

- Respect display cutouts and safe areas.

- Default vertical arrangement:

1. App identity / quiet lock mark.

2. Protected app icon and name, if available.

3. PIN instruction.

4. PIN indicators.

5. Keypad.

6. Fingerprint action.

7. Use-code or recovery action, where applicable.

### Code indicators

- Four indicators, because the existing PIN is four digits.

- Each indicator: 13dp diameter.

- Gap: 18dp.

- Empty: `textFaint` at low opacity.

- Filled: `primary`.

- Active transition: 120ms.

- Horizontal alignment: centre.

The typed code must remain masked. Never show typed digits.

### Keypad

Use the existing four-row, three-column keypad concept.

- Key width: equal thirds of the available keypad width.

- Key height: **64dp**.

- Horizontal gap: **18dp**.

- Vertical gap: **10dp**.

- Key background: white at 8% opacity.

- Key radius: 18dp.

- Digit: 23sp Medium.

- Digit colour: `textPrimary`.

- Minimum touch target: 64dp × 64dp.

- Use a 3 × 4 grid.

- The final row contains the existing delete/empty/action arrangement.

- The digit order must remain conventional: 1–2–3, 4–5–6, 7–8–9, then the bottom row.

- Do not mirror the numerical keypad for RTL.

### Fingerprint

- Fingerprint icon: 28dp.

- Touch target: at least 48dp × 48dp.

- Label: 12sp Medium.

- Existing label: **«بصمة»** / “Fingerprint”.

- Invoke the Android biometric prompt only when biometric authentication is available and enrolled.

- If unavailable, do not display an enabled fingerprint action.

### Forgot code

The current source does not implement a self-service forgotten-PIN recovery flow. Its existing message is:

- Arabic: **«لو نسيت الرمز، لازم تعيد تثبيت حِرز.»**

- English: “Forgetting the code means reinstalling Hirz.”

Do not present a fake “Forgot PIN” recovery route until the recovery-code feature in section 4.14 is implemented.

### Wrong PIN

Existing Arabic:

**«الرمز غير صحيح»**

Existing English:

“Wrong code”

- Show the message beneath the PIN instruction.

- Error colour: `danger`.

- Shake the PIN indicator group once over 260ms.

- Clear the entered PIN.

- Keep the keypad in place.

- Do not move the entire screen or flash the background red.

### Lockout

The supplied source does not define a lockout threshold or lockout countdown. Implement a lockout policy as a separate security requirement:

- After 5 consecutive failed attempts: 30-second delay.

- After the next 5 consecutive failures: 60-second delay.

- After each subsequent group of 5: double the delay, capped at 15 minutes.

- Display a countdown in the PIN instruction area.

- Disable keypad input during the countdown.

- Do not clear the stored PIN or silently reset the attempt count on activity recreation.

- A successful authentication resets the consecutive failure count.

These values are new product defaults, not existing source behaviour.

## 4.2 Home dashboard

**Status:** Existing screen in `HomeScreen.kt`.

### Header

- Top spacing: 34dp.

- Horizontal padding: 26dp.

- Date: 13sp Regular, `textFaint`.

- Gap: 10dp.

- Greeting: 34sp SemiBold, 44sp line height.

- Gap: 14dp.

- Protection status line below greeting.

Existing Arabic:

- «صباح الخير»

- «مساء الخير»

- «الحماية مفعّلة»

- «الحماية متوقفة»

Existing English:

- “Good morning”

- “Good evening”

- “Protection is on”

- “Protection is off”

### Protection status

- Status dot: 7dp.

- Dot-to-label gap: 8dp.

- Label: 13sp Regular.

- Active: primary.

- Inactive: textFaint.

- Status must reflect the actual Accessibility service state, not merely the user's preference.

### Protected apps hero card

- Outer horizontal margin: 26dp.

- Radius: 24dp.

- Inner padding: 24dp horizontal, 26dp vertical.

- Protected-app count: 68sp Light, 72sp line height.

- Gap below count: 10dp.

- Label: 16sp Medium.

- Gap before daily metrics: 22dp.

- Daily metrics displayed in one logical row.

Existing Arabic:

- «تطبيقات محميّة»

- «فتحة اليوم»

- «محاولة مرفوضة»

Existing English:

- “Protected apps”

- “unlocks today”

- “refused today”

### Secondary statistics

Two cards in one row:

- Gap: 14dp.

- Radius: 22dp.

- Padding: 18dp horizontal and vertical.

- Value: 23sp SemiBold.

- Label: 12sp Regular.

- Card width: equal.

Existing Arabic:

- «إشعارات مخفية»

- «محاولات مرفوضة»

Existing English:

- “Notifications hidden”

- “Refused attempts”

### Recent activity

- Section header: «آخر نشاط» / “Recent activity”.

- Show latest 3 entries.

- Use the standard grouped card and list-row components.

- App icon or fallback tile: 44dp.

- Tapping an entry opens the activity log.

Existing empty state:

- Title: **«لا نشاط بعد»**

- Body: **«الفتح والمحاولات المرفوضة والقفل التلقائي تظهر هنا. السجل لا يخرج من هذا الجهاز.»**

English:

- “Nothing yet”

- “Unlocks, refusals and auto-locks appear here. The log never leaves this device.”

## 4.3 Apps list

**Status:** Existing screen in `AppsScreen.kt`.

### Header

- Top spacing: 20dp.

- Horizontal padding: 26dp.

- Title: 30sp SemiBold.

- Subtitle: 13sp Regular.

- Existing Arabic:

- «التطبيقات»

- «اختار اللي حِرز يقفله.»

- Existing English:

- “Apps”

- “Choose what Hirz locks.”

The existing source uses the protected-app count as the subtitle. Preserve that count in the new layout, using:

- Arabic: `"%1$s من %2$s تطبيقًا محميًّا"`

- English: `"%1$s of %2$s apps protected"`

### Search

- Height: 52dp.

- Horizontal margin: 26dp.

- Radius: 18dp.

- Horizontal padding: 18dp.

- Search icon: 18dp.

- Icon-to-text gap: 10dp.

- Text: 16sp Regular.

- Existing Arabic hint: «ابحث عن تطبيق».

- Existing English hint: “Search apps”.

### App rows

- App icon: 44dp × 44dp.

- Icon radius: 13dp.

- Icon-to-text gap: 14dp.

- App name: 16sp Medium.

- Status: 12sp Regular.

- Switch: 44dp × 27dp.

- Horizontal padding: 26dp.

- Vertical padding: 12dp.

- Separator: 1dp.

Existing sections:

- «محميّة» / “Protected”

- «غير محميّة» / “Not protected”

Existing statuses:

- «مقفل» / “Locked”

- «غير مقفل» / “Not locked”

### Filters — new extension

Add filter chips immediately below search:

- All

- Protected

- Not protected

Arabic labels:

- «الكل»

- «محميّة»

- «غير محميّة»

Chip dimensions: 32dp high, 12dp horizontal padding, 16dp radius.

The filter row must scroll horizontally if necessary. It must not force the screen into a two-line header.

### Selection mode — new extension

Long-press an app row to enter selection mode.

- Selected row background: `primaryDeep` in dark mode.

- Selected indicator: 20dp check circle.

- App icon remains 44dp.

- Header changes to selected count.

- Show a bottom action bar with:

- Protect selected.

- Remove protection.

- Minimum action height: 48dp.

- Provide a clear cancel-selection action.

- Do not hide the system back action.

### Empty search state

Existing Arabic:

**«مفيش تطبيق بالاسم ده.»**

English:

“No app matches that name.”

Use the standard empty-state component. Do not show a blank list.

## 4.4 App detail

**Status:** New screen; the existing app list currently exposes a switch per row but has no dedicated detail screen.

Open by tapping an app row, not by tapping its switch.

### Header

- Back button.

- App icon: 64dp.

- App name: 23sp SemiBold.

- Package name: 12sp Regular, muted.

- Main protection status.

### Main card

Show:

- App icon and app name.

- Protected / not protected status.

- Primary protect/unprotect button.

- A short explanation of the effect.

Arabic copy:

- «حماية التطبيق»

- «التطبيق محمي»

- «التطبيق غير محمي»

- «إيقاف الحماية»

- «تفعيل الحماية»

### Optional details

Show only information available from Android:

- Installed app name.

- Package name.

- Version, if retrieved.

- System app indicator, if relevant.

Do not invent an app-specific risk score or security rating.

## 4.5 Add apps

**Status:** New extension. The current app picker already loads launchable installed apps.

### Entry point

Add a clearly visible “Add apps” action to the Apps screen.

Arabic: **«إضافة تطبيقات»**

### Layout

- Search field at top.

- Filter chips: All, Installed, System (only if system apps are actually available in the picker).

- App list with 44dp app icons.

- App name and package metadata where necessary.

- Checkbox or toggle at logical end.

- Bottom action area showing the number selected.

Arabic copy:

- «إضافة تطبيقات»

- «ابحث عن تطبيق»

- «تم اختيار %1$s»

- «إضافة»

- «إلغاء»

When the user confirms, update the protected-app set and return to the Apps screen.

## 4.6 Security and permissions

**Status:** Existing screen in `PermissionsScreen.kt`.

### Header

- Title: 30sp SemiBold.

- Subtitle: 13sp Regular.

- Existing Arabic:

- «الصلاحيات»

- `"%1$s من %2$s ممنوحة"`

- English:

- “Permissions”

- `"%1$s of %2$s granted"`

### Permission card

One grouped card containing the permission rows.

Each row:

- 44dp leading tile.

- 14dp icon-to-text gap.

- 16sp title.

- 13sp description.

- Trailing status or action.

- 15dp vertical padding.

- 20dp horizontal padding.

Existing permissions and Arabic descriptions:

| Permission | Arabic title | Arabic description |
| --- | --- | --- |
| Accessibility | إمكانية الوصول | ليعرف حِرز أي تطبيق فُتح. |
| Notification access | الوصول إلى الإشعارات | حتى لا يُظهر التطبيق المقفل محتواه. |
| Location | الموقع | لشبكات الواي فاي والأماكن الموثوقة. |
| Battery exemption | استثناء البطارية | حتى لا يوقف النظام القفل. |
| Device admin | مسؤول الجهاز | يجعل الحذف السريع أصعب. |
| Notifications | الإشعارات | حِرز يستخدمها لحالته فقط. |

English titles and descriptions must retain the existing resource values.

### Permission states

Granted:

- Arabic: «ممنوحة»

- English: “Granted”

- Colour: primary.

Not granted:

- Arabic: «منح»

- English: “Grant”

- Use secondary button.

The state must be re-read when returning from Android settings. Never optimistically mark a permission as granted.

### Footer

Existing Arabic:

**«كل حاجة بتشتغل على الجهاز. مفيش حساب ولا سيرفر ولا تتبع.»**

English:

“Everything runs on this phone. No account, no server, no tracking.”

### Continue

Existing Arabic: «متابعة»
English: “Continue”

Use the secondary button style, full width.

## 4.7 Trusted Wi-Fi

**Status:** Existing functionality is part of `RulesScreen.kt`, but it is not a separate screen.

Create a dedicated screen as a new extension.

### Header

Arabic:

- «شبكات الواي فاي»

- «افتح من غير قفل على شبكة تثق فيها»

English:

- “Wi-Fi networks”

- “Skip the lock on a network you trust”

### Current network card

Show:

- Current network name, if Android provides it.

- Connection state.

- Whether it is already trusted.

- Add/remove action.

Existing Arabic action:

**«وثّق الشبكة اللي أنا عليها»**

Existing no-network message:

**«مفيش اسم شبكة متاح. محتاج صلاحية الموقع عشان يقرأه.»**

### Trusted network list

Each row:

- Wi-Fi icon: 22dp.

- Network name: 16sp Medium.

- Supporting label: 13sp Regular.

- Remove action: secondary button.

- Row minimum height: 72dp.

Existing supporting copy:

**«افتح من غير قفل على شبكة تثق فيها»**

Existing removal label:

**«إزالة»**

Do not display the full network password. Hirz does not need it.

## 4.8 Trusted places

**Status:** Existing functionality is part of `RulesScreen.kt`, but it is not a separate screen.

Create a dedicated screen as a new extension.

### Header

Arabic:

- «الأماكن»

- «افتح من غير قفل في مكان تختاره»

English:

- “Places”

- “Skip the lock at a place you choose”

### Add current place

The current implementation uses the last known location and creates labels such as «مكان 1». The new design must make the action explicit and show the captured location before saving.

Arabic action:

**«أضف المكان ده»**

New confirmation content:

- «إضافة مكان موثوق؟»

- «سيتم استخدام موقعك لتحديد المكان.»

- «إضافة»

- «إلغاء»

### Place row

- Leading place icon: 22dp.

- Name: 16sp Medium.

- Supporting radius: 13sp Regular.

- Trailing remove action.

- Row minimum height: 72dp.

Default radius: **150 metres**, matching `TrustedPlace.radiusMeters` in the current data model.

Add a radius control:

- Range: 50–500m.

- Default: 150m.

- Step: 25m.

- Display the selected value in metres.

Do not show a place as trusted if location permission is unavailable or the location fix is stale.

## 4.9 Schedules

**Status:** Existing time-window functionality is part of `RulesScreen.kt`. The current implementation uses start/end hours and applies a saved window to every locked app.

Create a dedicated schedule screen as a new extension.

### Header

Arabic:

- «أوقات القفل»

- «التطبيق يفتح في ساعات محددة بس»

English:

- “Time windows”

- “Let an app open only during set hours”

### Existing schedule form

The current source defaults to:

- From: 23:00.

- To: 06:00.

Keep these defaults for the first schedule.

Existing Arabic labels:

- «من»

- «إلى»

- «أوقف القفل في الساعات دي»

- «بيتطبّق على كل التطبيقات المقفلة.»

### New schedule editor

Use:

- Time picker for start and end.

- Day-of-week chips.

- App scope selector.

- Save button.

- Remove schedule action.

Arabic copy:

- «جدول جديد»

- «الأيام»

- «كل التطبيقات المحمية»

- «تطبيقات محددة»

- «حفظ»

- «إزالة الجدول»

The source currently stores `TimeWindow` per package. If the UI offers a global schedule, the implementation must map it consistently to the relevant protected apps and avoid duplicate or conflicting rules.

Do not show a schedule as active when its underlying rules are not actually being applied.

## 4.10 Activity log

**Status:** Existing screen in `ActivityScreen.kt`.

### Header

Arabic:

- «سجل النشاط»

- «على هذا الجهاز فقط»

English:

- “Activity”

- “On this device only”

### Activity list

Each row:

- Leading status dot: 7dp.

- App icon/fallback tile: 44dp.

- Gap: 14dp.

- Event title: 16sp Medium.

- App name: 13sp Regular.

- Timestamp: 12sp Regular.

- Vertical padding: 13dp.

- Horizontal padding: 26dp.

Existing activity types:

| Event | Arabic |
| --- | --- |
| Unlocked | فُتح |
| Refused attempt | محاولة مرفوضة |
| Auto locked | قُفل تلقائيًا |
| Notification hidden | أُخفي إشعار |

English:

- “Unlocked”

- “Refused attempt”

- “Auto locked”

- “Notification hidden”

### Footer

Arabic:

**«السجل محفوظ على الجهاز ويمكن مسحه في أي وقت.»**

English:

“This log is stored on the phone and can be cleared at any time.”

### Clear log

Add a clear-log action in the app bar overflow or at the bottom of the screen.

Confirmation dialog:

- «مسح سجل النشاط؟»

- «لن يمكن استعادة السجل بعد مسحه.»

- «مسح السجل»

- «إلغاء»

Do not delete activity entries without confirmation.

## 4.11 Recovery code

**Status:** New extension. The current app only explains that forgetting the PIN requires reinstalling Hirz.

A recovery code must be a genuine recovery mechanism, not a visual-only screen.

### Setup

Present recovery setup after the user creates their PIN.

Arabic:

- «رمز الاسترداد»

- «احتفظ بالرمز في مكان آمن.»

- «لن يظهر مرة أخرى بعد إغلاق هذه الشاشة.»

- «نسخ الرمز»

- «لقد حفظت الرمز»

- «متابعة»

### Visual layout

- Recovery code inside a dedicated surface.

- Monospaced Latin/numeric characters.

- Font size: 20sp Medium.

- Character spacing: 2sp.

- Copy button: 48dp height.

- Confirmation checkbox.

- Continue disabled until the user confirms they saved the code.

### Recovery flow

- Enter recovery code.

- Validate it.

- Allow a new PIN to be set.

- Show success confirmation.

- Invalidate the old recovery code and generate a new one.

The underlying recovery data must be securely stored and verified. Do not display a recovery code that cannot actually recover the account state.

## 4.12 Settings — main screen

**Status:** Existing screen in `SettingsScreen.kt`.

### Header

- Title: «الإعدادات» / “Settings”

- Subtitle: «الإصدار الأول» / “First release”

### Section: Protection

Existing Arabic section title: **«الحماية»**

Rows:

1. «رمز الدخول» — “Lock code”

- Value: «٤ أرقام» — “4 digits”

- Tap opens Lock Code screen.

2. «القفل التلقائي» — “Auto lock”

- Value: «بعد %1$s ثانية» — “After %1$s seconds”

- Tap opens Auto Lock settings, not the general rules page.

3. «حماية من الحذف» — “Uninstall guard”

- Subtitle: «تحتاج صلاحية مسؤول الجهاز»

- English: “Uninstall guard” / “Needs device admin”

4. «الصلاحيات» — “Permissions”

- Tap opens permissions screen.

### Section: Privacy

Existing Arabic section title: **«الخصوصية»**

Rows:

1. «إخفاء محتوى الإشعارات»

- Subtitle: «يظهر اسم التطبيق فقط»

- English: “Hide notification content” / “App name only”

2. «إخفاء الأيقونة»

- Subtitle: «يُفتح بالرقم السري»

- English: “Hide the icon” / “Open it with the secret code”

3. «الوضع الميّت»

- Value: «مُفعّل»

- English: “Dead mode” / “On”

4. «سجل النشاط»

- Opens Activity Log.

### Section: Auto unlock

Existing Arabic section title: **«الفتح التلقائي»**

Rows:

1. «شبكات الواي فاي»

2. «الأماكن»

3. «أوقات القفل»

Use the existing subtitles from `strings.xml`.

### Footer

Arabic:

**«حِرز · بلا إعلانات · بلا حساب · بلا إنترنت»**

English:

“Hirz · no ads · no account · no internet”

## 4.13 Settings sub-screens

### A. Lock code

**Status:** Existing `LockCodeScreen.kt`.

Steps:

1. Enter current code.

2. Choose new code.

3. Repeat new code.

Existing Arabic:

- «اكتب الرمز الحالي»

- «اختار رمز»

- «أعد الرمز»

- «٤ أرقام، محفوظة مشفّرة على الجهاز.»

- «الرمزان مختلفان. جرّب تاني.»

- «الرمز غير صحيح»

- «لو نسيت الرمز، لازم تعيد تثبيت حِرز.»

Existing English strings must remain available.

Use the same PIN dots and keypad as the lock screen.

### B. Auto Lock

**Status:** New screen. The existing store has `autoLockSeconds`, defaulting to 60 seconds.

Header:

- «القفل التلقائي»

- “Auto lock”

Use a segmented control or single-choice list.

Options:

| Value | Arabic label |
| --- | --- |
| 0 | فورًا |
| 15 | بعد ١٥ ثانية |
| 30 | بعد ٣٠ ثانية |
| 60 | بعد دقيقة |
| 120 | بعد دقيقتين |
| 300 | بعد ٥ دقائق |

Default: **60 seconds**.

The selected value must persist and the screen must reflect the actual stored value.

### C. Notification privacy

**Status:** Existing toggle in Settings.

Use one grouped card:

- «إخفاء محتوى الإشعارات»

- «يظهر اسم التطبيق فقط»

The UI must describe the actual implemented behaviour. The current source cancels notifications rather than redacting them. Do not claim that it shows app name only unless the implementation is changed to do that.

### D. Hide icon

**Status:** Existing setting.

Arabic:

- «إخفاء الأيقونة»

- «يُفتح بالرقم السري»

Explain the effect in a confirmation dialog before hiding the launcher entry.

Dialog:

- «إخفاء أيقونة حِرز؟»

- «تأكد أنك تعرف طريقة فتح حِرز بعد إخفاء الأيقونة.»

- «إخفاء الأيقونة»

- «إلغاء»

Do not allow the user to enable hiding without a working recovery entry point.

### E. Dead mode

**Status:** Existing setting.

Arabic:

- «الوضع الميّت»

- «مُفعّل»

Existing dead-mode error screen copy:

- «تعذّر فتح التطبيق»

- «حدث خطأ غير متوقع. أعد المحاولة بعد قليل.»

- «إغلاق»

Do not make dead mode appear to be a malware or crash simulation. Explain its purpose in the UI before enabling it.

### F. Uninstall guard

**Status:** Existing setting, but the actual protection must be accurately represented.

Arabic:

- «حماية من الحذف»

- «تحتاج صلاحية مسؤول الجهاز»

Use a warning-style confirmation dialog describing the Device Admin permission and how to revoke it.

Never promise that this prevents all force-stop, uninstall, or device-management actions.

### G. Appearance

**Status:** New screen.

Entry in Settings:

- Arabic: «المظهر»

- English: “Appearance”

Contains:

- Theme selection.

- Dark/light/system appearance.

- Lock-screen customisation.

- Wallpaper preview.

### H. Recovery code

**Status:** New screen.

Entry:

- Arabic: «رمز الاسترداد»

- English: “Recovery code”

Allow the user to view recovery status and regenerate the code after confirming their PIN.

## 4.14 Onboarding

**Status:** Existing screen in `OnboardingScreen.kt`.

### First screen

- App name: «حِرز».

- Top spacing: 74dp.

- App name: 16sp Medium.

- Gap: 20dp.

- Headline: 34sp SemiBold.

- Gap below headline: 38dp.

Existing Arabic headline:

**«قفلٌ هادئ لتطبيقاتك.»**

Existing points:

1. «يقفل التطبيقات اللي تختارها بالرمز أو البصمة»

2. «يتنحّى على شبكتك أو في مكان تثق فيه»

3. «يخفي محتوى الإشعارات عن الشاشة»

Use 6dp green bullets and 14dp bullet-to-text gap.

Point spacing: 24dp.

Primary button:

- «ابدأ»

- Height: 54dp.

- Radius: 20dp.

Footer:

**«بلا إعلانات. بلا حساب. بلا إنترنت.»**

### PIN setup

Existing copy:

- «اختار رمز»

- «٤ أرقام. تقدر تضيف بصمة بعدين.»

- «أعد الرمز»

- «اكتب نفس الأربع أرقام تاني.»

- «الرمزان مختلفان. جرّب تاني.»

Use the same four-dot and keypad components as the lock screen.

After successful PIN confirmation, route to Permissions.

Do not claim that onboarding is complete until the required setup flow is actually completed or the user explicitly chooses to continue with optional permissions ungranted.

## 4.15 Dialogs, empty states and error states

Implement the following standard cases.

| Situation | Arabic copy | Presentation |
| --- | --- | --- |
| No recent activity | لا نشاط بعد | Empty state |
| No trusted rules | مفيش حاجة موثوقة بعد | Empty state |
| No matching app | مفيش تطبيق بالاسم ده. | Empty state |
| Wrong PIN | الرمز غير صحيح | Inline error |
| PIN mismatch | الرمزان مختلفان. جرّب تاني. | Inline error |
| No network name | مفيش اسم شبكة متاح. محتاج صلاحية الموقع عشان يقرأه. | Inline warning |
| Unexpected app failure | تعذّر فتح التطبيق | Full-screen error |
| Unexpected failure details | حدث خطأ غير متوقع. أعد المحاولة بعد قليل. | Full-screen error |
| Close error screen | إغلاق | Primary action |
| Remove item | إزالة | Secondary/destructive action |
| Permission required | منح | Secondary action |

Additional required dialogs:

**Remove trusted network**

- «إزالة الشبكة الموثوقة؟»

- «لن يتم تجاوز القفل عند الاتصال بهذه الشبكة.»

- «إزالة»

- «إلغاء»

**Remove trusted place**

- «إزالة المكان الموثوق؟»

- «سيتم إيقاف الفتح التلقائي في هذا المكان.»

- «إزالة»

- «إلغاء»

**Remove schedule**

- «إزالة الجدول؟»

- «سيتم إيقاف هذا الجدول.»

- «إزالة»

- «إلغاء»

**Permission unavailable**

- «الصلاحية غير مفعّلة»

- «افتح إعدادات الجهاز لمنح الصلاحية المطلوبة.»

- «فتح الإعدادات»

- «إلغاء»

# 5. RTL rules

RTL is a core product requirement, not a final translation pass.

## 5.1 Reading direction

When Arabic is active:

- Set the app layout direction to `LayoutDirection.Rtl`.

- Use logical `start` and `end` in all layout modifiers.

- Use `TextAlign.Start` for ordinary text.

- Use `Arrangement.Start` and `Arrangement.End` rather than hard-coded physical left/right arrangements.

- Do not manually reverse every row if Compose already handles layout direction.

When English is active:

- Set `LayoutDirection.Ltr`.

- Restore conventional left-to-right reading and navigation.

## 5.2 Icon placement

Arabic RTL:

- Leading icons sit on the right.

- Trailing values and actions sit on the left.

- Back arrow points to the right.

- Forward navigation chevron points to the left.

- Search icon sits at the right of the search field.

- The switch's on position is on the left.

- Section titles align right.

English LTR:

- Leading icons sit on the left.

- Trailing actions sit on the right.

- Back arrow points left.

- Forward chevron points right.

- Search icon sits on the left.

- Switch's on position is on the right.

- Section titles align left.

## 5.3 Bottom navigation

Logical tab order remains:

1. Home — الرئيسية

2. Apps — التطبيقات

3. Settings — الإعدادات

In Arabic RTL, the first logical tab appears at the right edge.

In English LTR, the first logical tab appears at the left edge.

Do not change the logical order of the tabs between languages.

## 5.4 Text alignment

- Arabic page titles: right aligned.

- Arabic section headings: right aligned.

- Arabic list labels: right aligned.

- Arabic body copy: right aligned.

- Arabic button labels: centred.

- PIN dots: centred.

- Numeric keypad: centred.

- Dashboard numbers: centred or aligned consistently within their card.

- Timestamps: use an explicit locale-aware formatting rule.

Do not centre ordinary paragraphs just because the interface is RTL.

## 5.5 Numbers

- Use locale-aware formatting for Arabic UI counts and dates.

- Arabic strings already use Arabic-Indic digits in several places, including «٤ أرقام».

- Use consistent number formatting within one screen.

- Do not mix Arabic-Indic and Western digits in the same counter or time label.

- Package names, version strings, IP addresses, and technical identifiers should remain in their original Latin form.

- PIN digits should remain consistent with the numeric keypad and system input method.

## 5.6 Mixed Arabic and Latin strings

Use explicit bidirectional formatting for strings containing both Arabic and Latin segments.

Examples:

- Wi-Fi network names.

- App package names.

- Email addresses.

- Version strings.

- Recovery codes.

- Technical identifiers.

Do not reverse the characters of an English package name or network name in RTL mode.

Use `BidiFormatter` or appropriate Unicode isolation for inserted LTR values.

## 5.7 What must never mirror

Do not mirror:

- Numerals.

- App icons.

- Brand marks.

- Fingerprint artwork.

- Lock artwork.

- The numeric keypad's digit order.

- Progress indicators whose order is meaningful.

- Media artwork.

- Recovery codes.

- Package names.

- Wi-Fi names.

- Time values.

- The meaning of status icons.

Mirror directional navigation icons and layout relationships only.

# 6. Lock screen customisation

**Status:** New product requirement. The current source does not implement these controls.

Add a dedicated lock-screen customisation screen under Appearance.

The screen must show a live preview that updates as the user changes controls. The preview must use the same composables and visual parameters as the actual lock screen, not a separate mock-up.

## 6.1 Wallpaper blur

Control: Slider.

- Range: 0–24dp blur radius.

- Default: **0dp**.

- Step: 1dp.

- Label: «تمويه الخلفية».

- Value label: `0` to `24`.

- Preview updates immediately.

- Blur applies to the wallpaper only, not the keypad or PIN indicators.

Arabic helper:

**«تحكم في وضوح الخلفية.»**

Do not blur the entire screen surface or make keypad text blurry.

## 6.2 Dim overlay

Control: Slider.

- Range: 0–80%.

- Default: **35%**.

- Step: 5%.

- Label: «تعتيم الخلفية».

- Display selected percentage.

- Preview updates immediately.

The overlay must preserve enough contrast for the PIN keypad and protected-app identity.

## 6.3 Code bar opacity

Control: Slider.

- Range: 20–100%.

- Default: **85%**.

- Step: 5%.

- Label: «شفافية شريط الرمز».

- Display selected percentage.

Apply opacity to the code-bar background only. Do not reduce the opacity of the typed-code indicators or the PIN text.

## 6.4 Keypad key opacity

Control: Slider.

- Range: 10–100%.

- Default: **35%**.

- Step: 5%.

- Label: «شفافية أزرار الأرقام».

- Display selected percentage.

Apply to the keypad key background. The digits remain at full text opacity.

The keypad must preserve adequate contrast even at the minimum value.

## 6.5 Typed code

The typed code must:

- Be horizontally centred.

- Remain masked.

- Use four indicators.

- Never display the actual digits.

- Use a fixed centred group width so the indicators do not shift as the user types.

- Animate dot fill over 120ms.

- Maintain a minimum 18dp gap between dots.

Arabic label:

**«الرمز»**

Do not expose the typed code in accessibility announcements or preview logs.

## 6.6 Live wallpaper preview

- Preview area: full available width.

- Preferred height: 440dp.

- Minimum height: 360dp.

- Radius: 24dp.

- Preview must show the selected wallpaper, blur, dim overlay, code bar, keypad, and theme.

- Preview must not trigger actual PIN validation.

- Preview keypad input must not unlock anything.

- Include a clear “Preview” label outside the simulated lock screen.

Arabic label:

**«معاينة شاشة القفل»**

## 6.7 Themes

Provide four selectable themes. These are lock-screen appearance themes and must not change security behaviour.

**1. Forest — الغابة**

Default theme. Quiet dark forest green.

- Background: `#07090A`

- Surface: `#101615`

- Accent: `#34D399`

- Text: `#ECF1EF`

**2. Midnight — منتصف الليل**

Cool, restrained blue-violet.

- Background: `#10131D`

- Surface: `#1A2030`

- Accent: `#91A8FF`

- Text: `#EEF1FA`

**3. Sand — الرمال**

Warm dark brown and muted sand.

- Background: `#17110E`

- Surface: `#211A15`

- Accent: `#D7A477`

- Text: `#F1E8DF`

**4. Mist — الضباب**

Soft light neutral theme.

- Background: `#F5F7F6`

- Surface: `#FFFFFF`

- Accent: `#087F5B`

- Text: `#17211D`

Default theme: **Forest**.

Theme selector:

- Four equal selectable cards.

- Card radius: 16dp.

- Minimum height: 104dp.

- Selected border: 2dp primary.

- Unselected border: 1dp hairline.

- Theme name: 13sp Medium.

- Selected indicator: 18dp check circle.

- Selection transition: 180ms.

## 6.8 Appearance screen control summary

| Setting | Range | Default | Step |
| --- | --- | --- | --- |
| Wallpaper blur | 0–24dp | 0dp | 1dp |
| Dim overlay | 0–80% | 35% | 5% |
| Code bar opacity | 20–100% | 85% | 5% |
| Key opacity | 10–100% | 35% | 5% |
| Theme | 4 options | Forest | One selection |

Persist all values locally. Preview changes must be reflected in the real lock screen after saving.

# 7. Jetpack Compose implementation notes

## 7.1 Theme architecture

Create one central theme layer. Do not define colours, typography, radii, or spacing independently inside individual screens.

Recommended structure:

Plain text`ui/
  theme/
    Color.kt
    ColorScheme.kt
    Type.kt
    Shapes.kt
    Spacing.kt
    Motion.kt
    Theme.kt
    LockScreenTheme.kt

  components/
    HirzScreen.kt
    HirzAppBar.kt
    HirzSectionHeader.kt
    HirzCard.kt
    HirzListRow.kt
    HirzSwitch.kt
    HirzButton.kt
    HirzChip.kt
    HirzSegmentedControl.kt
    HirzTextField.kt
    HirzDialog.kt
    HirzBottomSheet.kt
    HirzEmptyState.kt
    HirzSnackbar.kt
    PinDots.kt
    PinPad.kt
    AppIcon.kt

  screens/
    HomeScreen.kt
    AppsScreen.kt
    AppDetailScreen.kt
    AddAppsScreen.kt
    PermissionsScreen.kt
    TrustedWifiScreen.kt
    TrustedPlacesScreen.kt
    SchedulesScreen.kt
    ActivityScreen.kt
    RecoveryCodeScreen.kt
    SettingsScreen.kt
    LockCodeScreen.kt
    AppearanceScreen.kt
    LockScreenCustomizationScreen.kt
    OnboardingScreen.kt`This is a UI organisation proposal. Preserve the existing data and system-access layers unless a feature genuinely requires a change.

## 7.2 Theme tokens

Every value in this brief that is shared across screens must be a token.

At minimum, create:

- `HirzColors`

- `HirzTypography`

- `HirzShapes`

- `HirzSpacing`

- `HirzMotion`

- `HirzIconSizes`

- `HirzComponentSizes`

Do not scatter raw values such as `26.dp`, `24.dp`, `#34D399`, or `160` milliseconds across multiple files.

Use semantic names, for example:

Kotlin
```
HirzSpacing.screenHorizontal
HirzSpacing.cardRadius
HirzSpacing.listRowVertical
HirzMotion.toggleDuration
HirzColors.textMuted
HirzColors.primary
```

The exact implementation may use immutable objects or CompositionLocals, but there must be one source of truth.

## 7.3 Theme structure

Implement a theme selection model with:

- `Forest`

- `Midnight`

- `Sand`

- `Mist`

And an appearance preference:

- `System`

- `Light`

- `Dark`

The selected lock-screen theme must be independently configurable from the main app's light/dark preference.

The current project has a dark-only `HirzTheme`. Extend it to accept a colour scheme and theme preference rather than creating separate unrelated theme implementations.

All screens must use `MaterialTheme` and Hirz semantic tokens. Avoid hard-coded `Color(...)` values inside screen files.

## 7.4 Typography implementation

Keep the existing bundled font family.

Use the specified type scale in one `Typography` definition. Add named custom text styles only for cases that do not map cleanly to Material 3 defaults, such as the 68sp dashboard count.

Do not create a second font family for English. IBM Plex Sans Arabic must remain the consistent typeface across both languages.

## 7.5 State and persistence

Persist user-controlled settings:

- Protected app package names.

- PIN and recovery verification material.

- Auto-lock duration.

- Notification privacy preference.

- Hide-icon preference.

- Dead-mode preference.

- Uninstall guard preference.

- Trusted Wi-Fi networks.

- Trusted places and radius.

- Time windows.

- Activity history.

- Theme.

- Appearance mode.

- Wallpaper selection.

- Wallpaper blur.

- Dim overlay.

- Code-bar opacity.

- Key opacity.

The current `HirzStore` uses private `SharedPreferences` JSON storage. Keep the storage approach only if it can safely support the expanded data model and migration requirements. Do not silently discard existing user settings when adding new fields.

The UI must be state-driven. A composable must not display a stale copy of a setting after the underlying state changes.

## 7.6 Navigation

Preserve the existing three-tab navigation:

- Home

- Apps

- Settings

Keep secondary screens outside the bottom navigation:

- Activity

- Permissions

- Lock code

- Auto unlock

- Trusted Wi-Fi

- Trusted places

- Schedules

- App detail

- Add apps

- Recovery code

- Appearance

- Lock-screen customisation

Show the bottom navigation only on the three main tabs.

Use navigation arguments for app detail and other item-specific screens. Do not pass mutable UI objects through route strings.

## 7.7 Responsive layout

- Use the same 26dp content margins on standard phone widths.

- Constrain content width on tablets rather than stretching cards edge-to-edge.

- Keep the keypad centred and within a maximum width of 360dp.

- Use `WindowInsets` correctly.

- Support large font settings without clipping.

- Use scrolling on all settings and list screens.

- Ensure the bottom action area does not cover the last list item.

- Do not rely on a fixed screen height to position the keypad.

## 7.8 Accessibility

- Minimum touch target: 48dp × 48dp.

- Keypad keys: at least 64dp high.

- Provide meaningful content descriptions for actionable icons.

- Do not announce decorative icons.

- Expose toggle state to accessibility services.

- Provide clear focus order in RTL and LTR.

- Keep text contrast accessible in all four themes.

- Never rely on colour alone to communicate a state.

- Support Android font scaling.

- PIN indicators must have an accessible state description without exposing the entered PIN.

- Lock-screen preview controls must be labelled independently from the simulated keypad.

## 7.9 Functional integrity

The UI must reflect actual application behaviour.

In particular:

- Do not show protection as active if Accessibility is disabled.

- Do not show a permission as granted before Android confirms it.

- Do not claim notification redaction if notifications are actually cancelled.

- Do not claim that an uninstall guard blocks all uninstall or force-stop routes.

- Do not claim a trusted place is active if location data is unavailable or stale.

- Do not present an enabled lock-screen recovery feature until its recovery mechanism is implemented.

- Do not let a preview keypad trigger real authentication.

- Do not show a lock screen setting as saved until persistence succeeds.

# 8. Engineer acceptance checklist

The engineer must tick off every item before considering the design implementation complete.

## Design system

- IBM Plex Sans Arabic is used across Arabic and English.
- All four bundled font weights are registered correctly.
- The specified type scale is implemented.
- The dark palette matches the specified hex values.
- The light palette matches the specified hex values.
- All four lock-screen themes are implemented.
- Spacing values are centralised.
- Radii are centralised.
- Icon sizes and stroke widths are consistent.
- Motion durations and easing are centralised.
- No arbitrary per-screen colour values remain.

## Shared components

- App bar follows the 64dp specification.
- Section headers follow the specified spacing and typography.
- List rows use the correct padding and minimum heights.
- Switch dimensions, colours, and RTL behaviour are correct.
- Segmented controls follow the 44dp specification.
- Chips follow the 32dp specification.
- Primary and secondary buttons follow their dimensions.
- Text fields follow the 52dp specification.
- Dialogs use the specified radius, padding, and width.
- Bottom sheets use the specified top radius and handle.
- Empty states use consistent typography and spacing.
- Snackbars use consistent dimensions and durations.

## Main screens

- Home dashboard matches the specified hierarchy.
- Protected-app count is displayed correctly.
- Daily activity counts use real stored events.
- Recent activity shows the latest three entries.
- Apps screen displays real launchable apps.
- Apps search works.
- Protected and unprotected sections work.
- App filters work.
- Selection mode works.
- App detail shows the correct app.
- Add-apps flow updates the protected-app set.
- Permissions screen shows actual Android permission states.
- Permission states refresh after returning from Android settings.
- Trusted Wi-Fi can be added and removed.
- Trusted places can be added and removed.
- Trusted-place radius is editable and persisted.
- Schedules can be added, edited, and removed.
- Activity log shows actual events.
- Activity log can be cleared after confirmation.
- Recovery-code flow genuinely restores access.
- Lock-code flow verifies the current PIN before changing it.
- Auto-lock settings persist and are reflected in the UI.
- Notification privacy copy describes actual behaviour.
- Hide-icon flow cannot strand the user without an entry point.
- Uninstall guard copy accurately describes its limits.
- Appearance preferences persist.
- Lock-screen customisation preferences persist.
- Onboarding routes correctly into permissions setup.

## Lock screen

- Lock screen fills the display correctly.
- PIN remains masked.
- Four PIN indicators are centred.
- Keypad uses 64dp key height.
- Keypad horizontal gap is 18dp.
- Keypad vertical gap is 10dp.
- Numeric keypad order is unchanged in RTL.
- Fingerprint is displayed only when available.
- Wrong-PIN feedback is visible and restrained.
- Lockout countdown works and persists across activity recreation.
- Wallpaper blur defaults to 0dp.
- Dim overlay defaults to 35%.
- Code-bar opacity defaults to 85%.
- Key opacity defaults to 35%.
- Live preview uses the real lock-screen composables.
- Preview input cannot unlock a protected app.
- Forest is the default theme.
- All four themes render with adequate contrast.

## RTL and localisation

- Arabic layout direction is RTL.
- English layout direction is LTR.
- Back and forward icons point in the correct direction.
- Leading and trailing content positions are correct.
- Bottom navigation order is correct in both languages.
- Mixed Arabic and Latin strings display correctly.
- Package names and Wi-Fi names are not reversed.
- Numeric keypad is not mirrored.
- Dates and counters use consistent locale formatting.
- All existing Arabic strings are preserved unless explicitly revised.
- All new Arabic copy is included in `values-ar/strings.xml`.
- All new English copy is included in `values/strings.xml`.

## Quality and verification

- No clipped text at default font scale.
- No clipped text at 1.3× font scale.
- No overlapping bottom navigation or system navigation.
- All screens scroll correctly.
- All buttons and icons have functional actions.
- All destructive actions require confirmation.
- All settings survive process recreation.
- Existing user data survives app updates.
- Empty states are tested.
- Error states are tested.
- Permission-denied states are tested.
- RTL screenshots are reviewed.
- LTR screenshots are reviewed.
- Dark screenshots are reviewed.
- Light screenshots are reviewed.
- Lock-screen previews are tested on multiple screen sizes.
- Compose UI tests cover critical navigation and state changes.
- PIN, permission, trusted-location, and schedule behaviour receive functional tests.

**Final implementation standard:** Hirz must look quiet, consistent, and deliberate, while remaining completely honest about what the protection system is actually doing. The engineer must not substitute visual polish for correct security state, and must not invent functionality in the UI before its underlying behaviour exists.


