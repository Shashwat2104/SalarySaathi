# Feature Brief 07: Accessibility, Font Scaling, Dark Mode, RTL & Tablet Responsiveness

## Target Personas
- `anna` (Nexus 5, Android 11, 1.3x font scale, Light)
- `malik` (Pixel 7, Android 14, 1.0x font scale, Dark, Reduced Motion)
- `grace` (Pixel 7, Android 14, 2.0x font scale, High Contrast, Color Vision)
- `layla` (Pixel 6, Android 13, 1.15x font scale, Arabic RTL `ar-EG`)
- `lucia` (Pixel Tablet, Android 14, 1.15x font scale, Large Screen `>= 600dp`)

## Visual & Accessibility Audit Checklist
1. **Font Scaling (`1.3x` and `2.0x`)**:
   - Inspect Auth screen, bottom navigation labels (`Home`, `Staff`, `Attend`, `Finance`, `Payroll`), Jarvis quick-ask bar, stat summary cards, calendar weekday headers/cells, and modal dialogs.
   - Flag any clipped text, overlapping rows, truncated currency totals (`₹...`), or off-screen primary CTA buttons that cannot be reached by scrolling.
2. **Dark Mode (`Midnight Graphite`) & High Contrast**:
   - Verify text-to-surface contrast on every screen, snackbar, outlined text field, date picker, and status pill.
   - Check that no hardcoded light backgrounds leak into dark mode or obscure dark text.
3. **Right-to-Left (RTL) Mirroring (`layla`, `ar-EG`)**:
   - Confirm `android:supportsRtl="true"` mirrors navigation layout, back arrows, list item start/end alignment, and bottom sheet headers cleanly.
   - Flag unmirrored directional icons or broken bidirectional alignment on ₹ numbers and dates.
4. **Tablet Adaptive Layout (`lucia`, Pixel Tablet)**:
   - Confirm `SalarySaathiApp` replaces the bottom `NavigationBar` with the side `NavigationRail` (`rail_*`) when `maxWidth >= 600.dp`.
   - Check portrait and landscape rotation: no awkwardly stretched full-width inputs (`widthIn(max = 840.dp)` respected), dialogs remain centered and usable, and state survives rotation.
5. **Touch Targets & Semantics**:
   - Flag interactive icons, chips, or close buttons that appear cramped or smaller than 48dp touch area, or images/icons missing meaningful accessibility labels.
