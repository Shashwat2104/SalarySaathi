# Feature Brief 03: Attendance Calendar, Date/Time Pickers & Selfie Check-In

## Target Screens
- `AttendanceScreen` (`nav_attendance` / `rail_attendance`)
- Color-coded Attendance Calendar component
- Material 3 Date Picker & Time Picker dialogs
- `StaffHomeScreen` & `ManagerApprovalsScreen` (if signed in as Staff/Manager)

## Starting Conditions
- Signed into a staging `[QA-TEST]` company with at least 2 `[QA-TEST]` employees.

## Workflows to Explore
1. **Color-Coded Attendance Calendar**:
   - Navigate across dates and months in the calendar view.
   - Verify visual distinction and legend clarity for all 4 indicator states:
     - Green = Present
     - Blue = Half Day
     - Red = Absent
     - Grey = Not Filled
   - Under `grace` (200% font scale + color-vision simulation), check whether calendar day cells remain legible and status isn't conveyed solely by subtle color shifts.
2. **Date Picker Selection**:
   - Tap date selector to open the Material 3 DatePicker dialog.
   - Select yesterday and today; verify attendance list updates to match the chosen date.
3. **Individual & Bulk Attendance Marking**:
   - Mark `[QA-TEST] Raju Daily` as `PRESENT` with overtime hours (e.g., `2`), then change to `HALF_DAY` and verify calendar dot updates from green to blue.
   - Mark another `[QA-TEST]` employee as `ABSENT` and verify red indicator.
   - Test bulk mark action on a non-today staging date and verify feedback snackbar.
4. **Staff Selfie + GPS Check-In (when Staff/Manager role available)**:
   - Open Check-In tab, test time picker, grant Location & Camera permissions on emulator, capture virtual camera photo, and confirm **no `"Could not open captured image."`** error appears and Submit button enables cleanly.
   - Verify denying Camera/Location permission shows a graceful non-crashing recovery message.

## Edge Cases
- Month boundary switching (e.g., 30/31-day months and February).
- Calendar grid overflow on compact Nexus 5 (`anna`) and 200% font scale (`grace`).
- RTL calendar weekday alignment (`layla`).
- Tablet side-by-side / max-width spacing (`lucia`).
