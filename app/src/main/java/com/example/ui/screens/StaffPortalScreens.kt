package com.example.ui.screens

import com.example.ui.components.displayLabel
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.model.Advance
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseSettlementType
import com.example.data.model.nextMonthKey
import com.example.ui.components.formatIsoDateForDisplay
import com.example.ui.components.ExpenseSettlementPicker
import com.example.data.model.ExpenseStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PayrollRecord
import com.example.data.model.RecoveryMode
import com.example.data.model.WorkspaceRole
import com.example.data.model.currentDateIso
import com.example.data.model.currentMonthKey
import com.example.data.model.currentTimeDisplay
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.domain.DocumentBranding
import com.example.ui.components.AdvanceHistoryList
import com.example.ui.components.AttendanceMonthlyCalendarCard
import com.example.ui.components.CalendarDatePickerField
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.components.PillTone
import com.example.ui.components.expenseSettlementLine
import com.example.ui.components.plainNumber
import com.example.ui.components.signedInr
import com.example.data.model.roundMoney
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.example.domain.FormValidators
import com.example.domain.PayrollEngine
import com.example.ui.components.FieldValidationText
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.utils.AppErrorHandler
import com.example.utils.LocationAndImageHelper
import com.example.utils.LocationCapture
import com.example.utils.PayslipPdfGenerator
import com.example.utils.WhatsAppDeliveryHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

private const val TAG = "StaffPortal"

private fun humanize(name: String): String =
  name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }

@Composable
private fun attendanceLabel(name: String): String =
  AttendanceStatus.values().firstOrNull { it.name == name }?.displayLabel() ?: humanize(name)

@Composable
private fun categoryLabel(name: String): String =
  ExpenseCategory.values().firstOrNull { it.name == name }?.displayLabel() ?: humanize(name)

@Composable
private fun roleLabel(name: String): String =
  WorkspaceRole.values().firstOrNull { it.name == name }?.displayLabel() ?: humanize(name)

// "Pending" next to "Not final" read like two states; on a payslip it means the salary is not paid yet.
@Composable
private fun paymentLabel(name: String): String =
  if (name == PaymentStatus.PENDING.name) stringResource(R.string.staff_not_paid)
  else PaymentStatus.values().firstOrNull { it.name == name }?.displayLabel() ?: humanize(name)

/** "2026-12-13" -> "13 Dec 2026". Returns the input unchanged if it is not an ISO date. */
private tailrec fun android.content.Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is android.content.ContextWrapper -> baseContext.findActivity()
  else -> null
}

private fun openAppSettings(context: android.content.Context) {
  runCatching {
    context.startActivity(
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
  }
}

@Composable
fun PhotoThumbnail(
  base64: String?,
  uriString: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
) {
  val bitmap = remember(base64) { LocationAndImageHelper.decodeBase64ToImageBitmap(base64) }
  if (bitmap != null) {
    Image(
      bitmap = bitmap,
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
      modifier = modifier,
    )
  } else if (!uriString.isNullOrBlank()) {
    AsyncImage(
      model = Uri.parse(uriString),
      contentDescription = contentDescription,
      contentScale = ContentScale.Crop,
      modifier = modifier,
    )
  }
}

@Composable
fun StaffHomeScreen(
  data: CompanyWorkspaceData,
  userEmail: String,
  onSelectCompany: (String) -> Unit,
  onOpenJoinCompany: () -> Unit,
  onApplyAttendance: (
    status: String,
    checkInTime: String,
    lat: Double,
    lng: Double,
    address: String,
    selfieBase64: String,
    notes: String?,
    onResult: (String?) -> Unit,
  ) -> Unit,
  onSubmitExpense: (Expense, (String?) -> Unit) -> Unit,
  onRequestAdvance: (Advance, (String?) -> Unit) -> Unit,
  // The bottom bar owns the tab: 0 = Today, 1 = Requests, 2 = History.
  activeTab: Int = 0,
  // Bell and profile (Settings) buttons for the top bar.
  notificationBell: @Composable () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  // The company is checked further down: every remember call must run first, or a camera result
  // that arrives while the company reloads loses its state (finding N6).
  val myEmployee = data.myEmployee
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val today = remember { currentDateIso() }
  val todayRecord = remember(data.attendance, today, myEmployee) {
    data.attendance.firstOrNull {
      it.date == today && (it.staffUid == data.currentUserId || (myEmployee != null && it.employeeId == myEmployee.id))
    }
  }

  var showCompanyMenu by remember { mutableStateOf(false) }
  var selectedStatus by rememberSaveable { mutableStateOf(AttendanceStatus.PRESENT.name) }
  var notes by rememberSaveable { mutableStateOf("") }
  var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
  var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
  // Set when the camera returns; the photo is processed in a LaunchedEffect, not in the result callback.
  var selfieToProcess by rememberSaveable { mutableStateOf(false) }
  var cameraReturnedUriString by rememberSaveable { mutableStateOf<String?>(null) }
  var cameraThumbBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var selfieBase64 by rememberSaveable { mutableStateOf<String?>(null) }
  var savedLat by rememberSaveable { mutableStateOf<Double?>(null) }
  var savedLng by rememberSaveable { mutableStateOf<Double?>(null) }
  var savedAddr by rememberSaveable { mutableStateOf<String?>(null) }
  val locationCapture = if (savedLat != null && savedLng != null && savedAddr != null) {
    LocationCapture(savedLat!!, savedLng!!, savedAddr!!)
  } else {
    null
  }
  var captureError by remember { mutableStateOf<String?>(null) }
  var isLocating by remember { mutableStateOf(false) }
  var reapplyingRejected by remember(todayRecord?.updatedAt, todayRecord?.approvalStatus) { mutableStateOf(false) }
  var staffCalMonthKey by remember { mutableStateOf(currentMonthKey()) }
  var staffCalSelectedDate by remember { mutableStateOf(today) }

  var permissionBlockedMessage by remember { mutableStateOf<String?>(null) }
  var isSubmittingAttendance by remember { mutableStateOf(false) }
  var showMiscExpenseSheet by rememberSaveable { mutableStateOf(false) }
  var showAdvanceRequestDialog by rememberSaveable { mutableStateOf(false) }

  // Fallback preview-only camera contract (works on emulators / OEM cameras that ignore EXTRA_OUTPUT)
  val cameraPreviewFallbackLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicturePreview(),
  ) { bitmap ->
    if (bitmap != null) {
      scope.launch {
        runCatching {
          LocationAndImageHelper.compressBitmapToBase64(bitmap)
        }.onSuccess { b64 ->
          selfieBase64 = b64
          captureError = null
        }.onFailure { err ->
          Log.w(TAG, "Selfie processing failed", err)
          captureError = "Could not use that photo. Please take the selfie again."
        }
      }
    } else {
      captureError = "Camera capture cancelled or unavailable. You can retry or pick a photo."
    }
  }

  // Zero-permission Photo Picker backup if camera hardware is unavailable
  val selfiePhotoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        runCatching {
          LocationAndImageHelper.compressUriToBase64(context, uri)
        }.onSuccess { b64 ->
          selfieBase64 = b64
          captureError = null
        }.onFailure { err ->
          Log.w(TAG, "Photo pick failed", err)
          captureError = "Could not open that photo. Please pick a different one."
        }
      }
    }
  }

  // Primary full-resolution camera intent with explicit FileProvider URI read/write grants + multi-layer fallback
  val cameraIntentLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    val filePath = pendingCameraFilePath
    val returnedUri = result.data?.data
    // The typed getter can throw on Android 13; a throw here would drop the photo with no message.
    val thumbBitmap: Bitmap? = runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        result.data?.getParcelableExtra("data", Bitmap::class.java)
      } else {
        @Suppress("DEPRECATION")
        result.data?.extras?.get("data") as? Bitmap
      }
    }.getOrNull()
    // Some phone cameras return "cancelled" after Retake then Done, but the photo is already in our file.
    val savedFile = filePath?.let { java.io.File(it) }?.takeIf { it.exists() && it.length() > 0L }
    if (result.resultCode == Activity.RESULT_CANCELED && savedFile == null) {
      captureError = "No photo came back from the camera. Tap Take selfie to try again, or pick a photo from your gallery."
    } else if (result.resultCode == Activity.RESULT_OK || savedFile != null) {
      cameraReturnedUriString = returnedUri?.toString()
      cameraThumbBitmap = thumbBitmap
      captureError = null
      selfieToProcess = true
    } else {
      captureError = "The camera did not return a photo. Opening the camera again."
      runCatching { cameraPreviewFallbackLauncher.launch(null) }
        .onFailure { captureError = "The camera did not return a photo. Pick a photo from your gallery." }
    }
  }

  // Runs again if the screen leaves and comes back before the work ends, because the flag is saved.
  LaunchedEffect(selfieToProcess) {
    if (!selfieToProcess) return@LaunchedEffect
    val filePath = pendingCameraFilePath
    val uri = pendingCameraUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
    val returnedUri = cameraReturnedUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
    val thumbBitmap = cameraThumbBitmap
    val encoded = runCatching {
      val file = filePath?.let { java.io.File(it) }
      if (file != null && file.exists() && file.length() > 0L) {
        LocationAndImageHelper.compressFileToBase64(file)
      } else if (uri != null) {
        LocationAndImageHelper.compressUriToBase64(context, uri)
      } else {
        throw IllegalStateException("Missing camera output file")
      }
    }.recoverCatching {
      if (it is CancellationException) throw it
      if (uri != null) LocationAndImageHelper.compressUriToBase64(context, uri) else throw it
    }.recoverCatching {
      if (it is CancellationException) throw it
      if (returnedUri != null) LocationAndImageHelper.compressUriToBase64(context, returnedUri) else throw it
    }.recoverCatching {
      if (it is CancellationException) throw it
      if (thumbBitmap != null) LocationAndImageHelper.compressBitmapToBase64(thumbBitmap) else throw it
    }
    // Keep the flag set when cancelled, so the work starts again when the screen comes back.
    encoded.exceptionOrNull()?.let { if (it is CancellationException) throw it }
    encoded.onSuccess { b64 ->
      selfieBase64 = b64
      captureError = null
    }.onFailure { err ->
      Log.w(TAG, "Camera photo failed", err)
      captureError = "The camera photo could not be used. Tap Take selfie to try again, or pick a photo from your gallery."
    }
    cameraThumbBitmap = null
    selfieToProcess = false
  }

  fun launchSelfieCameraNow() {
    captureError = null
    runCatching {
      val file = LocationAndImageHelper.createSelfieCaptureFile(context)
      val uri = LocationAndImageHelper.getUriForFile(context, file)
      pendingCameraFilePath = file.absolutePath
      pendingCameraUriString = uri.toString()
      val intent = LocationAndImageHelper.buildCameraCaptureIntent(context, uri)
      cameraIntentLauncher.launch(intent)
    }.onFailure {
      runCatching {
        cameraPreviewFallbackLauncher.launch(null)
      }.onFailure { fallbackErr ->
        Log.w(TAG, "No camera available", fallbackErr)
        captureError = "No camera app found on this phone. Tap 'Or pick photo from gallery' instead."
      }
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      permissionBlockedMessage = null
      launchSelfieCameraNow()
    } else if (context.findActivity()?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA) } == false) {
      permissionBlockedMessage = "Camera access is turned off for this app. Open settings to allow it, or pick a photo from your gallery."
    } else {
      captureError = "Camera permission denied. Allow camera access or tap 'Or pick photo from gallery' to attach a selfie."
    }
  }

  fun fetchGpsNow() {
    isLocating = true
    captureError = null
    scope.launch {
      LocationAndImageHelper.fetchCurrentLocation(context)
        .onSuccess { cap ->
          savedLat = cap.latitude
          savedLng = cap.longitude
          savedAddr = cap.address
        }
        .onFailure { err ->
          Log.w(TAG, "Location failed", err)
          captureError = (err as? IllegalStateException)?.message
            ?: "Could not get your location. Check that location is turned on and try again."
        }
      isLocating = false
    }
  }

  fun hasLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

  // Daily check-in: fetch the location when the form opens, so staff do not need a separate tap (finding C11).
  val checkInFormOpen = activeTab == 0 && myEmployee != null && (todayRecord == null || reapplyingRejected)
  LaunchedEffect(checkInFormOpen) {
    if (checkInFormOpen && savedLat == null && !isLocating && hasLocationPermission()) fetchGpsNow()
  }

  val locationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (granted) {
      permissionBlockedMessage = null
      fetchGpsNow()
    } else if (context.findActivity()?.let {
        ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_FINE_LOCATION) ||
          ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_COARSE_LOCATION)
      } == false
    ) {
      permissionBlockedMessage = "Location access is turned off for this app. Open settings to allow it. Attendance needs your location."
    } else {
      captureError = "Location permission is required to verify your attendance check-in."
    }
  }

  val myExpenses = remember(data.expenses, data.currentUserId, myEmployee?.id) {
    data.expenses.filter {
      it.staffUid == data.currentUserId || (myEmployee != null && it.employeeId == myEmployee.id)
    }
  }
  val myAdvances = remember(data.advances, data.currentUserId, myEmployee?.id) {
    data.advances.filter {
      it.staffUid == data.currentUserId || (myEmployee != null && it.employeeId == myEmployee.id)
    }
  }
  val myAttendance = remember(data.attendance, data.currentUserId, myEmployee?.id) {
    data.attendance.filter {
      it.staffUid == data.currentUserId || (myEmployee != null && it.employeeId == myEmployee.id)
    }
  }
  // A manager also receives the team's records; show only the user's own payslips, newest first.
  val myPayslips = remember(data.payrollRecords, data.currentUserId, myEmployee?.id) {
    data.payrollRecords
      .filter { it.staffUid == data.currentUserId || (myEmployee != null && it.employeeId == myEmployee.id) }
      .sortedByDescending { it.periodKey }
  }

  // These sheets hold rememberSaveable camera state; keep them above the early return so a brief null company does not drop it.
  if (showMiscExpenseSheet && myEmployee != null) {
    StaffMiscExpenseSheet(
      employeeId = myEmployee.id,
      employeeName = myEmployee.name,
      isManager = data.myRole == WorkspaceRole.MANAGER,
      onDismiss = { showMiscExpenseSheet = false },
      onSubmit = onSubmitExpense,
    )
  }

  if (showAdvanceRequestDialog && myEmployee != null) {
    StaffAdvanceRequestDialog(
      employeeId = myEmployee.id,
      employeeName = myEmployee.name,
      onDismiss = { showAdvanceRequestDialog = false },
      onSubmit = onRequestAdvance,
    )
  }

  val company = data.selectedCompany ?: return

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
  ) {
    Spacer(Modifier.height(8.dp))

    // Minimalist Top Bar: Company Switcher + Sign Out
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = stringResource(R.string.staff_switch_company), role = Role.Button) { showCompanyMenu = true }
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("staff_company_switcher"),
        ) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                Icons.Default.Business,
                contentDescription = stringResource(R.string.staff_switch_company),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Spacer(Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f, fill = false)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                company.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
            Text(
              myEmployee?.employeeCode ?: userEmail,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        DropdownMenu(expanded = showCompanyMenu, onDismissRequest = { showCompanyMenu = false }) {
          data.companies.forEach { comp ->
            DropdownMenuItem(
              text = { Text(comp.name) },
              onClick = {
                onSelectCompany(comp.id)
                showCompanyMenu = false
              },
              leadingIcon = {
                if (comp.id == company.id) {
                  Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                }
              },
            )
          }
          DropdownMenuItem(
            text = { Text(stringResource(R.string.staff_join_another_company)) },
            leadingIcon = { Icon(Icons.Default.GroupAdd, contentDescription = null) },
            onClick = {
              showCompanyMenu = false
              onOpenJoinCompany()
            },
          )
          // "Register my own company" lives in Settings, not here (finding C22).
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        notificationBell()
      }
    }

    Spacer(Modifier.height(14.dp))

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      when (activeTab) {
        // C12: an unlinked account cannot check in, so show one clear state instead of the form.
        0 -> if (myEmployee == null) {
          item {
            MinimalEmptyState(
              icon = Icons.Default.Person,
              title = stringResource(R.string.staff_profile_not_linked_title),
              subtitle = stringResource(R.string.staff_unlinked_profile_text),
              modifier = Modifier.testTag("staff_unlinked_profile_state"),
            )
          }
        } else {
          item {
            MinimalCard(contentPadding = 16.dp) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(stringResource(R.string.role_my_attendance_today), style = MaterialTheme.typography.titleMedium)
                  Text(
                    formatIsoDateForDisplay(today),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (todayRecord != null && !reapplyingRejected) {
                  StatusPill(
                    text = todayRecord.approvalStatus.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() },
                    tone = when (todayRecord.approvalStatus) {
                      AttendanceApprovalStatus.APPROVED.name -> PillTone.SUCCESS
                      AttendanceApprovalStatus.REJECTED.name -> PillTone.DANGER
                      else -> PillTone.WARNING
                    },
                  )
                }
              }

              Text(
                if (data.myRole == WorkspaceRole.MANAGER) {
                  stringResource(R.string.staff_manager_attendance_note)
                } else {
                  stringResource(R.string.staff_attendance_intro)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              if (todayRecord != null && !reapplyingRejected) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                      stringResource(R.string.staff_status_value, attendanceLabel(todayRecord.status)),
                      style = MaterialTheme.typography.titleSmall,
                    )
                    if (!todayRecord.checkInTime.isNullOrBlank()) {
                      Text(
                        stringResource(R.string.staff_check_in_value, todayRecord.checkInTime.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (!todayRecord.locationAddress.isNullOrBlank()) {
                      Text(
                        stringResource(R.string.staff_location_value, todayRecord.locationAddress.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (!todayRecord.selfieBase64.isNullOrBlank()) {
                      PhotoThumbnail(
                        base64 = todayRecord.selfieBase64,
                        uriString = null,
                        contentDescription = stringResource(R.string.staff_submitted_selfie_cd),
                        modifier = Modifier
                          .fillMaxWidth()
                          .height(150.dp)
                          .clip(RoundedCornerShape(12.dp)),
                      )
                    }
                    if (!todayRecord.approvedByName.isNullOrBlank()) {
                      Text(
                        stringResource(R.string.staff_reviewed_by, todayRecord.approvedByName.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (!todayRecord.rejectionReason.isNullOrBlank()) {
                      Text(
                        stringResource(R.string.staff_reason_value, todayRecord.rejectionReason.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                      )
                    }
                    if (todayRecord.approvalStatus == AttendanceApprovalStatus.REJECTED.name && myEmployee != null) {
                      OutlinedButton(
                        onClick = { reapplyingRejected = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                          .fillMaxWidth()
                          .heightIn(min = 48.dp)
                          .testTag("reapply_attendance_button"),
                      ) {
                        Text(stringResource(R.string.staff_apply_again))
                      }
                    }
                  }
                }
              } else {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  FilterChip(
                    selected = selectedStatus == AttendanceStatus.PRESENT.name,
                    onClick = { selectedStatus = AttendanceStatus.PRESENT.name },
                    label = { Text(stringResource(R.string.staff_full_day)) },
                    modifier = Modifier.weight(1f),
                  )
                  FilterChip(
                    selected = selectedStatus == AttendanceStatus.HALF_DAY.name,
                    onClick = { selectedStatus = AttendanceStatus.HALF_DAY.name },
                    label = { Text(stringResource(R.string.staff_half_day)) },
                    modifier = Modifier.weight(1f),
                  )
                }

                val hasCameraPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                  PackageManager.PERMISSION_GRANTED
                if (!hasCameraPermission || !hasLocationPermission()) {
                  Text(
                    "Why we ask: the camera takes your check-in selfie and location confirms where you checked in. Both are used only for attendance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      val hasCameraPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                      ) == PackageManager.PERMISSION_GRANTED
                      if (hasCameraPerm) {
                        launchSelfieCameraNow()
                      } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                      }
                    },
                    enabled = !selfieToProcess,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("capture_selfie_button"),
                  ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (selfieBase64 == null) "1. Take selfie" else "1. ✓ Retake", maxLines = 2, textAlign = TextAlign.Center)
                  }

                  OutlinedButton(
                    onClick = {
                      val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                      val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                      if (hasFine || hasCoarse) {
                        fetchGpsNow()
                      } else {
                        locationPermissionLauncher.launch(
                          arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                      }
                    },
                    enabled = !isLocating,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("capture_location_button"),
                  ) {
                    if (isLocating) {
                      CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                      Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (locationCapture == null) "2. Get location" else "2. ✓ Refresh", maxLines = 2, textAlign = TextAlign.Center)
                  }
                }

                if (permissionBlockedMessage != null) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                      .fillMaxWidth()
                      .semantics { liveRegion = LiveRegionMode.Polite },
                  ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      Text(
                        permissionBlockedMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                      )
                      TextButton(
                        onClick = { openAppSettings(context) },
                        modifier = Modifier
                          .heightIn(min = 48.dp)
                          .testTag("open_app_settings_button"),
                      ) {
                        Text("Open settings")
                      }
                    }
                  }
                }

                TextButton(
                  onClick = {
                    selfiePhotoPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
                  contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                  modifier = Modifier.testTag("pick_selfie_fallback_button"),
                ) {
                  Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Or pick photo from gallery", style = MaterialTheme.typography.labelMedium)
                }

                if (selfieBase64 != null) {
                  PhotoThumbnail(
                    base64 = selfieBase64,
                    uriString = null,
                    contentDescription = "Captured check-in selfie preview",
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(160.dp)
                      .clip(RoundedCornerShape(12.dp)),
                  )
                }

                // The time is the phone's clock when Submit is tapped; staff cannot change it (finding C4).
                Text(
                  "Check-in time is recorded when you tap Submit.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.testTag("staff_checkin_time_note"),
                )

                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      Icons.Default.LocationOn,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      locationCapture?.address
                        ?: if (isLocating) "Finding your location..." else "Tap 'Get location' to add where you are.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                if (!captureError.isNullOrBlank()) {
                  Text(
                    captureError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                  )
                }

                OutlinedTextField(
                  value = notes,
                  onValueChange = { notes = it },
                  label = { Text(stringResource(R.string.staff_note_label)) },
                  singleLine = true,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth(),
                )

                val submitBlocker = when {
                  myEmployee == null -> stringResource(R.string.staff_not_linked_blocker)
                  selfieBase64 == null && selfieToProcess -> "Getting your selfie ready…"
                  selfieBase64 == null -> "Take a selfie first."
                  locationCapture == null -> "Waiting for location. Tap Get location."
                  else -> null
                }
                Button(
                  onClick = {
                    if (isSubmittingAttendance) return@Button
                    val loc = locationCapture ?: return@Button
                    val b64 = selfieBase64 ?: return@Button
                    isSubmittingAttendance = true
                    captureError = null
                    onApplyAttendance(
                      selectedStatus,
                      currentTimeDisplay(),
                      loc.latitude,
                      loc.longitude,
                      loc.address,
                      b64,
                      notes.trim().takeIf { it.isNotEmpty() },
                    ) { err ->
                      isSubmittingAttendance = false
                      if (err == null) reapplyingRejected = false else captureError = err
                    }
                  },
                  enabled = submitBlocker == null && !isSubmittingAttendance,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("apply_attendance_button"),
                ) {
                  if (isSubmittingAttendance) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                  }
                  Text(stringResource(if (reapplyingRejected) R.string.staff_submit_again else R.string.staff_submit_attendance))
                }
                if (submitBlocker != null) {
                  Text(
                    submitBlocker,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        1 -> {
          if (myEmployee == null) {
            item {
              Text(
                stringResource(R.string.staff_unlinked_profile_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("staff_unlinked_requests_reason"),
              )
            }
          }
          // Two clean quick-request cards
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              MinimalCard(
                onClick = { showMiscExpenseSheet = true },
                enabled = myEmployee != null,
                contentPadding = 16.dp,
                modifier = Modifier
                  .weight(1f)
                  .testTag("staff_apply_expense_card"),
              ) {
                Icon(
                  Icons.Default.Receipt,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.size(22.dp),
                )
                Text(stringResource(R.string.staff_claim_expense), style = MaterialTheme.typography.titleSmall)
                Text(
                  stringResource(R.string.staff_reimbursed_in_salary),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              MinimalCard(
                onClick = { showAdvanceRequestDialog = true },
                enabled = myEmployee != null,
                contentPadding = 16.dp,
                modifier = Modifier
                  .weight(1f)
                  .testTag("staff_request_advance_card"),
              ) {
                Icon(
                  Icons.Default.AccountBalanceWallet,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.size(22.dp),
                )
                Text(stringResource(R.string.staff_request_advance), style = MaterialTheme.typography.titleSmall)
                Text(
                  stringResource(R.string.staff_recovered_next_month),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          if (myExpenses.isEmpty() && myAdvances.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.Receipt,
                title = stringResource(R.string.staff_no_requests_title),
                subtitle = stringResource(R.string.staff_no_requests_subtitle),
              )
            }
          }

          if (myExpenses.isNotEmpty()) {
            item { MinimalSectionHeader(stringResource(R.string.staff_my_expense_claims)) }
            items(myExpenses, key = { it.id }) { exp ->
              MinimalCard(contentPadding = 14.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      "${categoryLabel(exp.category)} • ${exp.description}",
                      style = MaterialTheme.typography.titleSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      "${formatIsoDateForDisplay(exp.transactionDate)} • ${expenseSettlementLine(exp)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Spacer(Modifier.width(8.dp))
                  val expApproved = exp.status == ExpenseStatus.APPROVED.name || exp.status == ExpenseStatus.REIMBURSED.name
                  val expRejected = exp.status == ExpenseStatus.REJECTED.name
                  Text(
                    if (expRejected) formatInr(exp.amount) else signedInr(exp.amount, if (exp.isDeduction) "-" else "+"),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = when {
                      expRejected -> MaterialTheme.colorScheme.error
                      !expApproved -> MaterialTheme.colorScheme.onSurfaceVariant
                      exp.isDeduction -> MaterialTheme.colorScheme.error
                      else -> MaterialTheme.colorScheme.secondary
                    },
                    fontWeight = FontWeight.Bold,
                  )
                }
                if (!exp.rejectionReason.isNullOrBlank()) {
                  Text(
                    stringResource(R.string.staff_reason_value, exp.rejectionReason.orEmpty()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                  )
                }
                StatusPill(
                  text = expenseStageLabel(exp.status),
                  tone = when (exp.status) {
                    ExpenseStatus.APPROVED.name, ExpenseStatus.REIMBURSED.name -> PillTone.SUCCESS
                    ExpenseStatus.REJECTED.name -> PillTone.DANGER
                    else -> PillTone.WARNING
                  },
                )
              }
            }
          }

          if (myAdvances.isNotEmpty()) {
            item { MinimalSectionHeader(stringResource(R.string.staff_my_salary_advances)) }
            items(myAdvances, key = { it.id }) { adv ->
              val advTx = remember(data.advanceTransactions, adv.id) {
                data.advanceTransactions.filter { it.advanceId == adv.id }
              }
              MinimalCard(contentPadding = 14.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    formatInr(adv.amount),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                    fontWeight = FontWeight.Bold,
                  )
                  StatusPill(
                    text = adv.status.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() },
                    tone = when (adv.status) {
                      "ACTIVE", "SETTLED" -> PillTone.SUCCESS
                      "REJECTED" -> PillTone.DANGER
                      else -> PillTone.WARNING
                    },
                  )
                }
                Text(
                  stringResource(
                    R.string.staff_recovery_line,
                    adv.recoveryStartMonth?.let { monthLabel(it) } ?: stringResource(R.string.staff_next_month),
                    formatInr(adv.remainingBalance),
                  ),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AdvanceHistoryList(advTx)
              }
            }
          }
        }

        else -> {
          item { MinimalSectionHeader(stringResource(R.string.role_my_attendance_calendar)) }
          item {
            AttendanceMonthlyCalendarCard(
              monthKey = staffCalMonthKey,
              selectedIsoDate = staffCalSelectedDate,
              records = myAttendance,
              totalActiveStaffCount = 1,
              singleEmployeeMode = true,
              onSelectDate = { picked ->
                staffCalSelectedDate = picked
                staffCalMonthKey = picked.take(7)
              },
              onChangeMonth = { newMonth -> staffCalMonthKey = newMonth },
            )
          }

          if (myAttendance.isNotEmpty()) {
            item { MinimalSectionHeader(stringResource(R.string.role_my_recent_checkins)) }
            items(myAttendance.take(10), key = { it.id }) { att ->
              MinimalCard(contentPadding = 14.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${formatIsoDateForDisplay(att.date)} • ${attendanceLabel(att.status)}", style = MaterialTheme.typography.titleSmall)
                    if (!att.checkInTime.isNullOrBlank()) {
                      Text(
                        "${att.checkInTime}${att.locationAddress?.let { " • $it" } ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    if (att.selfieBase64.isNullOrBlank() && att.selfieDeletedAt != null) {
                      Text(
                        stringResource(R.string.staff_selfie_removed_short),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  Spacer(Modifier.width(8.dp))
                  StatusPill(
                    text = att.approvalStatus.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() },
                    tone = when (att.approvalStatus) {
                      AttendanceApprovalStatus.APPROVED.name -> PillTone.SUCCESS
                      AttendanceApprovalStatus.REJECTED.name -> PillTone.DANGER
                      else -> PillTone.WARNING
                    },
                  )
                }
              }
            }
          }

          if (myPayslips.isNotEmpty()) {
            item { MinimalSectionHeader(stringResource(R.string.staff_my_payslips)) }
            items(myPayslips, key = { it.id }) { rec ->
              val advSummary = remember(rec, myAdvances, data.advanceTransactions) {
                DocumentBranding.advanceSummaryForRecord(rec, myAdvances, data.advanceTransactions)
              }
              MinimalCard(contentPadding = 14.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column {
                    Text(monthLabel(rec.periodKey), style = MaterialTheme.typography.titleSmall)
                    Text(
                      stringResource(R.string.staff_take_home_pay),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    formatInr(rec.netPayable),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                  )
                }
                PayslipBreakdownRows(rec, Modifier.testTag("staff_payslip_breakdown_${rec.periodKey}"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                  StatusPill(text = paymentLabel(rec.paymentStatus), tone = PillTone.NEUTRAL)
                  if (rec.paymentStatus != PaymentStatus.PAID.name && rec.paymentStatus != PaymentStatus.APPROVED.name) {
                    StatusPill(text = stringResource(R.string.staff_not_final), tone = PillTone.WARNING, modifier = Modifier.testTag("staff_payslip_not_final_${rec.periodKey}"))
                  }
                }
                if (advSummary.hasContent) {
                  Text(
                    advSummary.deductionDate?.let {
                      stringResource(R.string.staff_advance_balance_after_deducted, formatInr(advSummary.remainingBalanceAfter), formatIsoDateForDisplay(it))
                    } ?: stringResource(R.string.staff_advance_balance_after, formatInr(advSummary.remainingBalanceAfter)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                val pdfOpenErrorText = stringResource(R.string.staff_payslip_open_error)
                var pdfError by remember { mutableStateOf<String?>(null) }
                OutlinedButton(
                  onClick = {
                    pdfError = null
                    runCatching {
                      val pdf = PayslipPdfGenerator.generatePayslipPdf(
                        context = context,
                        company = company,
                        employee = myEmployee,
                        record = rec,
                        advances = myAdvances,
                        advanceTransactions = data.advanceTransactions,
                      )
                      WhatsAppDeliveryHelper.openPdfViewer(context, pdf.contentUri)
                    }.onFailure {
                      Log.w(TAG, "Payslip PDF failed", it)
                      pdfError = pdfOpenErrorText
                    }
                  },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("staff_view_payslip_pdf_${rec.periodKey}"),
                ) {
                  Text(stringResource(R.string.staff_download_payslip))
                }
                if (pdfError != null) FieldValidationText(errorMessage = pdfError)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PayslipLine(label: String, value: String, valueColor: Color = Color.Unspecified) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono), color = valueColor)
  }
}

/** Label/value rows for a salary record. Used in the staff payslip and the manager approval card. */
@Composable
private fun PayslipBreakdownRows(rec: PayrollRecord, modifier: Modifier = Modifier) {
  val otherDeductions = rec.loanRecovery + rec.epfDeduction + rec.otherDeductions
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    PayslipLine(stringResource(R.string.staff_gross_earnings), formatInr(rec.grossEarnings))
    if (rec.reimbursements > 0.0) PayslipLine(stringResource(R.string.staff_reimbursements), signedInr(rec.reimbursements))
    if (rec.expenseDeductions > 0.0) PayslipLine(stringResource(R.string.staff_expense_deductions), signedInr(rec.expenseDeductions, "-"))
    if (rec.advanceRecovery > 0.0) PayslipLine(stringResource(R.string.staff_advance_recovery), signedInr(rec.advanceRecovery, "-"))
    if (otherDeductions > 0.0) PayslipLine(stringResource(R.string.staff_other_deductions), signedInr(otherDeductions, "-"))
    if (roundMoney(rec.previousPeriodAdjustment) != 0.0) {
      PayslipLine(stringResource(R.string.staff_correction), signedInr(rec.previousPeriodAdjustment))
    }
    PayslipLine(stringResource(R.string.staff_net_pay), formatInr(rec.netPayable))
    if (rec.carryForwardBalance > 0.0) PayslipLine(stringResource(R.string.staff_carried_to_next_month), formatInr(rec.carryForwardBalance))
  }
}

@Composable
fun ManagerApprovalsScreen(
  data: CompanyWorkspaceData,
  onApproveAttendance: (AttendanceRecord, (String?) -> Unit) -> Unit,
  onRejectAttendance: (AttendanceRecord, String, (String?) -> Unit) -> Unit,
  onManagerApproveExpense: (Expense, (String?) -> Unit) -> Unit,
  onManagerRejectExpense: (Expense, String, (String?) -> Unit) -> Unit,
  onApproveSalary: (PayrollRecord, (String?) -> Unit) -> Unit,
  requestedTabEvent: Pair<Int, Long>? = null,
  notificationBell: @Composable () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var tab by rememberSaveable { mutableIntStateOf(0) } // 0 = Same-Day Attendance, 1 = Misc Expenses, 2 = Salary, 3 = Team
  LaunchedEffect(requestedTabEvent) {
    requestedTabEvent?.let { (targetTab, _) -> tab = targetTab.coerceIn(0, 3) }
  }
  var rejectAttTarget by remember { mutableStateOf<AttendanceRecord?>(null) }
  var rejectExpTarget by remember { mutableStateOf<Expense?>(null) }
  var forwardingExpenseIds by remember { mutableStateOf<Set<String>>(emptySet()) }
  var forwardErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var approveAttTarget by remember { mutableStateOf<AttendanceRecord?>(null) }
  var approveSalaryTarget by remember { mutableStateOf<PayrollRecord?>(null) }
  var isApproving by remember { mutableStateOf(false) }
  var approveError by remember { mutableStateOf<String?>(null) }

  val pendingAtt = data.pendingAttendanceForApproval
  val pendingExp = data.pendingExpensesForMyReview
  val pendingSalaries = data.salariesAwaitingMyApproval

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
  ) {
    Spacer(Modifier.height(8.dp))
    com.example.ui.components.ScreenTopHeader(
      title = stringResource(R.string.role_team_approvals),
      subtitle = stringResource(R.string.staff_approvals_subtitle),
      trailing = { notificationBell() },
    )
    Spacer(Modifier.height(12.dp))

    // Scrollable so each label stays on one line on a 360 dp screen.
    ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp, modifier = Modifier.fillMaxWidth()) {
      listOf(
        stringResource(R.string.staff_tab_attendance, pendingAtt.size),
        stringResource(R.string.staff_tab_expenses, pendingExp.size),
        stringResource(R.string.staff_tab_salary, pendingSalaries.size),
        stringResource(R.string.staff_tab_team, data.employees.size),
      ).forEachIndexed { index, label ->
        Tab(
          selected = tab == index,
          onClick = { tab = index },
          text = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) },
          modifier = Modifier
            .heightIn(min = 48.dp)
            .then(if (index == 2) Modifier.testTag("manager_salary_tab") else Modifier),
        )
      }
    }
    Spacer(Modifier.height(14.dp))

    LazyColumn(
      contentPadding = PaddingValues(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      when (tab) {
        0 -> {
          val ownerOnlyCount = data.pendingAttendanceForOwnerOnlyCount
          if (ownerOnlyCount > 0) {
            item {
              Text(
                pluralStringResource(R.plurals.staff_owner_only_pending, ownerOnlyCount, ownerOnlyCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("manager_owner_only_pending"),
              )
            }
          }
          if (pendingAtt.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.EventAvailable,
                title = stringResource(R.string.staff_all_caught_up),
                subtitle = stringResource(R.string.staff_no_checkins_waiting),
              )
            }
          } else {
            items(pendingAtt, key = { it.id }) { rec ->
              PendingAttendanceApprovalCard(
                record = rec,
                onApprove = { approveError = null; approveAttTarget = rec },
                onReject = { rejectAttTarget = rec },
              )
            }
          }
        }

        1 -> {
          if (pendingExp.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.Receipt,
                title = stringResource(R.string.staff_no_pending_expenses),
                subtitle = stringResource(R.string.staff_all_expenses_reviewed),
              )
            }
          } else {
            items(pendingExp, key = { it.id }) { exp ->
              MinimalCard(contentPadding = 16.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${exp.employeeName} • ${categoryLabel(exp.category)}", style = MaterialTheme.typography.titleSmall)
                    Text(
                      "${exp.description} • ${formatIsoDateForDisplay(exp.transactionDate)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Spacer(Modifier.width(8.dp))
                  Text(
                    formatInr(exp.amount),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                    fontWeight = FontWeight.Bold,
                  )
                }
                if (!exp.receiptBase64.isNullOrBlank() || !exp.receiptUri.isNullOrBlank()) {
                  PhotoThumbnail(
                    base64 = exp.receiptBase64,
                    uriString = exp.receiptUri,
                    contentDescription = stringResource(R.string.staff_expense_bill_receipt_cd),
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(120.dp)
                      .clip(RoundedCornerShape(10.dp)),
                  )
                }
                val forwarding = exp.id in forwardingExpenseIds
                forwardErrors[exp.id]?.let { FieldValidationText(it) }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  OutlinedButton(
                    onClick = { rejectExpTarget = exp },
                    enabled = !forwarding,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.staff_reject))
                  }
                  // Disabled while saving, so a double tap cannot forward the claim twice (finding C16).
                  Button(
                    onClick = {
                      forwardingExpenseIds = forwardingExpenseIds + exp.id
                      forwardErrors = forwardErrors - exp.id
                      onManagerApproveExpense(exp) { err ->
                        forwardingExpenseIds = forwardingExpenseIds - exp.id
                        if (err != null) forwardErrors = forwardErrors + (exp.id to err)
                      }
                    },
                    enabled = !forwarding,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(if (forwarding) R.string.staff_sending else R.string.staff_forward_to_owner))
                  }
                }
              }
            }
          }
        }

        2 -> {
          if (pendingSalaries.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.EventAvailable,
                title = stringResource(R.string.staff_no_salaries_title),
                subtitle = stringResource(R.string.staff_no_salaries_subtitle),
              )
            }
          } else {
            items(pendingSalaries, key = { it.id }) { rec ->
              MinimalCard(contentPadding = 14.dp, modifier = Modifier.testTag("salary_approval_${rec.employeeCode}")) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(rec.employeeName, style = MaterialTheme.typography.titleSmall)
                    Text(
                      stringResource(
                        if (rec.payableDays == 1.0) R.string.staff_salary_period_day else R.string.staff_salary_period_days,
                        monthLabel(rec.periodKey),
                        com.example.domain.PayrollEngine.dayNumber(rec.payableDays),
                      ).let { if (rec.isCustom) stringResource(R.string.staff_with_custom, it) else it },
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    formatInr(rec.netPayable),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                    fontWeight = FontWeight.Bold,
                  )
                }
                PayslipBreakdownRows(rec, Modifier.testTag("salary_breakdown_${rec.employeeCode}"))
                if (!rec.explanationSummary.isNullOrBlank()) {
                  Text(
                    PayrollEngine.readableExplanation(rec.explanationSummary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Button(
                  onClick = { approveError = null; approveSalaryTarget = rec },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("manager_approve_salary_${rec.employeeCode}"),
                ) {
                  Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(stringResource(R.string.staff_approve))
                }
              }
            }
          }
        }

        else -> {
          items(data.employees, key = { it.id }) { emp ->
            MinimalCard(contentPadding = 14.dp) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                InitialsAvatar(name = emp.name)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(emp.name, style = MaterialTheme.typography.titleSmall)
                  Text(
                    "${emp.employeeCode} • ${roleLabel(emp.role)} • ${emp.mobile}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                StatusPill(
                  text = emp.status.lowercase().replaceFirstChar { it.uppercase() },
                  tone = if (emp.status == "ACTIVE") PillTone.SUCCESS else PillTone.NEUTRAL,
                )
              }
            }
          }
        }
      }
    }
  }

  approveAttTarget?.let { rec ->
    ConfirmActionDialog(
      title = stringResource(R.string.staff_approve_attendance_title),
      message = stringResource(R.string.staff_approve_attendance_message, rec.employeeName, attendanceLabel(rec.status), formatIsoDateForDisplay(rec.date)),
      confirmLabel = stringResource(R.string.staff_approve),
      isDestructive = false,
      isProcessing = isApproving,
      errorMessage = approveError,
      onConfirm = {
        isApproving = true
        approveError = null
        onApproveAttendance(rec) { err ->
          isApproving = false
          if (err == null) approveAttTarget = null else approveError = err
        }
      },
      onDismiss = { approveAttTarget = null; approveError = null },
    )
  }

  approveSalaryTarget?.let { rec ->
    ConfirmActionDialog(
      title = stringResource(R.string.staff_approve_salary_title),
      message = stringResource(R.string.staff_approve_salary_message, rec.employeeName, formatInr(rec.netPayable), monthLabel(rec.periodKey)),
      confirmLabel = stringResource(R.string.staff_approve),
      isDestructive = false,
      isProcessing = isApproving,
      errorMessage = approveError,
      onConfirm = {
        isApproving = true
        approveError = null
        onApproveSalary(rec) { err ->
          isApproving = false
          if (err == null) approveSalaryTarget = null else approveError = err
        }
      },
      onDismiss = { approveSalaryTarget = null; approveError = null },
    )
  }

  rejectAttTarget?.let { rec ->
    ReasonPromptDialog(
      title = stringResource(R.string.staff_reject_attendance),
      subtitle = "${rec.employeeName} (${formatIsoDateForDisplay(rec.date)})",
      label = stringResource(R.string.staff_reason_for_rejecting),
      onDismiss = { rejectAttTarget = null },
      onConfirm = { reason, done ->
        onRejectAttendance(rec, reason) { err ->
          if (err == null) rejectAttTarget = null
          done(err)
        }
      },
    )
  }

  rejectExpTarget?.let { exp ->
    ReasonPromptDialog(
      title = stringResource(R.string.staff_reject_expense),
      subtitle = "${exp.employeeName} • ${formatInr(exp.amount)}",
      label = stringResource(R.string.staff_reason_for_rejecting),
      onDismiss = { rejectExpTarget = null },
      onConfirm = { reason, done ->
        onManagerRejectExpense(exp, reason) { err ->
          if (err == null) rejectExpTarget = null
          done(err)
        }
      },
    )
  }
}

@Composable
fun PendingAttendanceApprovalCard(
  record: AttendanceRecord,
  onApprove: () -> Unit,
  onReject: () -> Unit,
) {
  MinimalCard(
    contentPadding = 16.dp,
    modifier = Modifier.testTag("pending_att_card_${record.employeeId}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("${record.employeeName} (${roleLabel(record.submittedByRole)})", style = MaterialTheme.typography.titleSmall)
        Text(
          "${formatIsoDateForDisplay(record.date)} • ${attendanceLabel(record.status)} • ${record.checkInTime ?: stringResource(R.string.staff_no_time_recorded)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (record.overtimeHours > 0.0) {
          Text(
            stringResource(R.string.staff_overtime_value, plainNumber(record.overtimeHours)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("pending_att_overtime"),
          )
        }
        // Server time: older app versions let staff type any check-in time (finding C4).
        record.createdAt?.toDate()?.let { sentAt ->
          Text(
            "Received by server: ${SimpleDateFormat("d MMM, hh:mm a", Locale.US).format(sentAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("pending_att_server_time"),
          )
        }
      }
      StatusPill(text = stringResource(R.string.staff_pending), tone = PillTone.WARNING)
    }

    if (!record.locationAddress.isNullOrBlank()) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
          Icons.Default.LocationOn,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          record.locationAddress,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (!record.selfieBase64.isNullOrBlank()) {
      PhotoThumbnail(
        base64 = record.selfieBase64,
        uriString = null,
        contentDescription = stringResource(R.string.staff_attendance_selfie_cd, record.employeeName),
        modifier = Modifier
          .fillMaxWidth()
          .height(170.dp)
          .clip(RoundedCornerShape(12.dp)),
      )
    } else if (record.selfieDeletedAt != null) {
      Text(
        stringResource(R.string.staff_selfie_removed_long),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (!record.notes.isNullOrBlank()) {
      Text(
        stringResource(R.string.staff_note_value, record.notes.orEmpty()),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(
        onClick = onReject,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .testTag("reject_att_button"),
      ) {
        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.staff_reject))
      }
      Button(
        onClick = onApprove,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .testTag("approve_att_button"),
      ) {
        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.staff_approve))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StaffMiscExpenseSheet(
  employeeId: String,
  employeeName: String,
  isManager: Boolean,
  onDismiss: () -> Unit,
  onSubmit: (Expense, (String?) -> Unit) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isSubmitting by remember { mutableStateOf(false) }
  // Swiping the sheet away during a save would hide its result.
  val sheetState = rememberModalBottomSheetState(
    skipPartiallyExpanded = true,
    confirmValueChange = { it != SheetValue.Hidden || !isSubmitting },
  )
  var category by rememberSaveable { mutableStateOf(ExpenseCategory.MISCELLANEOUS.name) }
  var description by rememberSaveable { mutableStateOf("") }
  var amountText by rememberSaveable { mutableStateOf("") }
  var expenseDate by rememberSaveable { mutableStateOf(currentDateIso()) }
  var settlementType by rememberSaveable { mutableStateOf(ExpenseSettlementType.REIMBURSE.name) }
  var settleThisMonth by rememberSaveable { mutableStateOf(true) }
  var submitError by remember { mutableStateOf<String?>(null) }
  var receiptBase64 by remember { mutableStateOf<String?>(null) }
  var receiptError by remember { mutableStateOf<String?>(null) }
  var compressingReceipt by remember { mutableStateOf(false) }
  var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
  var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
  // Set when the camera returns; the photo is processed in a LaunchedEffect, not in the result callback (finding N6).
  var billToProcess by rememberSaveable { mutableStateOf(false) }
  var billReturnedUriString by rememberSaveable { mutableStateOf<String?>(null) }
  var billThumbBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var hasSubmitted by remember { mutableStateOf(false) }
  val descFocus = remember { FocusRequester() }
  val amountFocus = remember { FocusRequester() }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      compressingReceipt = true
      scope.launch {
        runCatching {
          LocationAndImageHelper.compressUriToBase64(context, uri)
        }.onSuccess { b64 ->
          receiptBase64 = b64
          receiptError = null
        }.onFailure { err ->
          receiptError = AppErrorHandler.handle("attach bill photo", err, "StaffExpenseSheet").message
        }
        compressingReceipt = false
      }
    }
  }

  val cameraPreviewFallback = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicturePreview(),
  ) { bitmap ->
    if (bitmap != null) {
      compressingReceipt = true
      scope.launch {
        runCatching { LocationAndImageHelper.compressBitmapToBase64(bitmap) }
          .onSuccess { b64 ->
            receiptBase64 = b64
            receiptError = null
          }
          .onFailure { err ->
            receiptError = AppErrorHandler.handle("capture bill photo", err, "StaffExpenseSheet").message
          }
        compressingReceipt = false
      }
    }
  }

  val cameraIntentLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    // Some phone cameras return "cancelled" after Retake then Done, but the photo is already in our file.
    val savedFile = pendingCameraFilePath?.let { java.io.File(it) }?.takeIf { it.exists() && it.length() > 0L }
    if (result.resultCode != Activity.RESULT_OK && savedFile == null) return@rememberLauncherForActivityResult
    billReturnedUriString = result.data?.data?.toString()
    // The typed getter can throw on Android 13; a throw here would drop the photo with no message.
    billThumbBitmap = runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        result.data?.getParcelableExtra("data", Bitmap::class.java)
      } else {
        @Suppress("DEPRECATION")
        result.data?.extras?.get("data") as? Bitmap
      }
    }.getOrNull()
    billToProcess = true
  }

  // Runs again if the sheet leaves and comes back before the work ends, because the flag is saved.
  LaunchedEffect(billToProcess) {
    if (!billToProcess) return@LaunchedEffect
    compressingReceipt = true
    val filePath = pendingCameraFilePath
    val uri = pendingCameraUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
    val returnedUri = billReturnedUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
    val thumbBitmap = billThumbBitmap
    val encoded = runCatching {
      val file = filePath?.let { java.io.File(it) }
      if (file != null && file.exists() && file.length() > 0L) {
        LocationAndImageHelper.compressFileToBase64(file)
      } else if (uri != null) {
        LocationAndImageHelper.compressUriToBase64(context, uri)
      } else {
        throw IllegalStateException("Missing captured bill photo")
      }
    }.recoverCatching {
      if (it is CancellationException) throw it
      if (returnedUri != null) LocationAndImageHelper.compressUriToBase64(context, returnedUri) else throw it
    }.recoverCatching {
      if (it is CancellationException) throw it
      if (thumbBitmap != null) LocationAndImageHelper.compressBitmapToBase64(thumbBitmap) else throw it
    }
    // Keep the flag set when cancelled, so the work starts again when the sheet comes back.
    encoded.exceptionOrNull()?.let { if (it is CancellationException) throw it }
    encoded.onSuccess { b64 ->
      receiptBase64 = b64
      receiptError = null
    }.onFailure { err ->
      receiptError = AppErrorHandler.handle("capture bill photo", err, "StaffExpenseSheet").message
    }
    compressingReceipt = false
    billThumbBitmap = null
    billToProcess = false
  }

  fun launchBillCamera() {
    val prepared = runCatching {
      val file = LocationAndImageHelper.createReceiptCaptureFile(context)
      val uri = LocationAndImageHelper.getUriForFile(context, file)
      val intent = LocationAndImageHelper.buildReceiptCameraIntent(context, uri)
      Triple(file.absolutePath, uri, intent)
    }
    prepared.onSuccess { (path, uri, intent) ->
      pendingCameraFilePath = path
      pendingCameraUriString = uri.toString()
      runCatching { cameraIntentLauncher.launch(intent) }.onFailure {
        runCatching { cameraPreviewFallback.launch(null) }.onFailure {
          receiptError = "Camera is unavailable on this device. Choose a photo from your gallery instead."
        }
      }
    }.onFailure {
      runCatching { cameraPreviewFallback.launch(null) }.onFailure {
        receiptError = "Camera is unavailable on this device. Choose a photo from your gallery instead."
      }
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      launchBillCamera()
    } else {
      receiptError = "Camera permission is needed to snap a bill photo. You can still attach one from your gallery."
    }
  }

  ModalBottomSheet(onDismissRequest = { if (!isSubmitting) onDismiss() }, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(stringResource(R.string.staff_claim_expense), style = MaterialTheme.typography.headlineSmall)
      Text(
        stringResource(if (isManager) R.string.staff_expense_intro_manager else R.string.staff_expense_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ExpenseCategory.selectable.forEach { cat ->
          FilterChip(
            selected = category == cat.name,
            onClick = { category = cat.name },
            label = { Text(cat.displayLabel(), maxLines = 1) },
          )
        }
      }

      ExpenseSettlementPicker(
        settlementType = settlementType,
        onSettlementTypeChange = { settlementType = it },
        settleThisMonth = settleThisMonth,
        onSettleThisMonthChange = { settleThisMonth = it },
        showSettlementType = false,
      )

      OutlinedTextField(
        value = description,
        onValueChange = {
          description = it
          if (hasSubmitted) {
            fieldErrors = FormValidators.validateExpenseForm(true, it, amountText).fieldErrors
          }
        },
        label = { Text(stringResource(R.string.staff_description_label)) },
        placeholder = { Text(stringResource(R.string.staff_description_placeholder)) },
        isError = fieldErrors.containsKey("description"),
        supportingText = {
          FieldValidationText(
            errorMessage = fieldErrors["description"],
            testTagName = "staff_expense_desc_error",
          )
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(descFocus)
          .testTag("staff_expense_desc_input"),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = amountText,
          onValueChange = {
            val filtered = it.filter { c -> c.isDigit() || c == '.' }
            amountText = filtered
            if (hasSubmitted) {
              fieldErrors = FormValidators.validateExpenseForm(true, description, filtered).fieldErrors
            }
          },
          label = { Text(stringResource(R.string.staff_amount_label)) },
          isError = fieldErrors.containsKey("amount"),
          supportingText = {
            FieldValidationText(
              errorMessage = fieldErrors["amount"],
              testTagName = "staff_expense_amount_error",
            )
          },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .focusRequester(amountFocus)
            .testTag("staff_expense_amount_input"),
        )
        CalendarDatePickerField(
          value = expenseDate,
          onDateSelected = { expenseDate = it },
          label = stringResource(R.string.staff_date),
          testTagName = "staff_expense_date_picker",
          modifier = Modifier.weight(1f),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
              launchBillCamera()
            } else {
              cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
          },
          enabled = !isSubmitting && !compressingReceipt,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("staff_expense_camera_button"),
        ) {
          Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Snap bill")
        }
        OutlinedButton(
          onClick = {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          enabled = !isSubmitting && !compressingReceipt,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("staff_expense_gallery_button"),
        ) {
          Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (receiptBase64 == null) "Gallery" else "Change")
        }
      }

      if (receiptBase64 != null) {
        PhotoThumbnail(
          base64 = receiptBase64,
          uriString = null,
          contentDescription = "Expense bill preview",
          modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(12.dp)),
        )
      }
      if (!receiptError.isNullOrBlank()) {
        FieldValidationText(errorMessage = receiptError)
      }

      if (!submitError.isNullOrBlank()) {
        FieldValidationText(errorMessage = submitError, testTagName = "staff_expense_submit_error")
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 24.dp),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(
          onClick = onDismiss,
          enabled = !isSubmitting,
          modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.staff_cancel)) }
        Spacer(Modifier.width(8.dp))
        Button(
          onClick = {
            if (isSubmitting || compressingReceipt) return@Button
            hasSubmitted = true
            val result = FormValidators.validateExpenseForm(true, description, amountText)
            fieldErrors = result.fieldErrors
            if (!result.isValid) {
              when (result.firstErrorField) {
                "description" -> runCatching { descFocus.requestFocus() }
                "amount" -> runCatching { amountFocus.requestFocus() }
              }
              return@Button
            }
            isSubmitting = true
            submitError = null
            val amt = amountText.toDoubleOrNull() ?: 0.0
            onSubmit(
              Expense(
                employeeId = employeeId,
                employeeName = employeeName,
                category = category,
                description = description.trim(),
                amount = amt,
                transactionDate = expenseDate.ifBlank { currentDateIso() },
                receiptBase64 = receiptBase64,
                status = ExpenseStatus.PENDING_MANAGER.name,
                settlementType = settlementType,
                settlementMonth = if (settleThisMonth) currentMonthKey() else nextMonthKey(currentMonthKey()),
              )
            ) { err ->
              isSubmitting = false
              if (err == null) onDismiss() else submitError = err
            }
          },
          enabled = !isSubmitting && !compressingReceipt,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("staff_submit_expense_button"),
        ) {
          Text(
            when {
              compressingReceipt -> "Preparing receipt..."
              isSubmitting -> stringResource(R.string.staff_submitting)
              else -> stringResource(R.string.staff_submit_claim)
            },
          )
        }
      }
    }
  }
}

@Composable
private fun StaffAdvanceRequestDialog(
  employeeId: String,
  employeeName: String,
  onDismiss: () -> Unit,
  onSubmit: (Advance, (String?) -> Unit) -> Unit,
) {
  var amountText by rememberSaveable { mutableStateOf("") }
  var reason by rememberSaveable { mutableStateOf("") }
  var submitError by remember { mutableStateOf<String?>(null) }
  var amountError by remember { mutableStateOf<String?>(null) }
  var reasonError by remember { mutableStateOf<String?>(null) }
  var hasSubmitted by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  val amountFocus = remember { FocusRequester() }
  val reasonFocus = remember { FocusRequester() }
  val nextMonth = remember { monthLabel(nextMonthKey(currentMonthKey())) }
  val advanceAmountLabel = stringResource(R.string.staff_advance_amount)
  val reasonFieldLabel = stringResource(R.string.staff_reason)
  val advanceReasonExample = stringResource(R.string.staff_advance_reason_example)

  fun validateAll(amtRaw: String, rsn: String): Boolean {
    amountError = FormValidators.validatePositiveAmount(
      fieldLabel = advanceAmountLabel,
      rawValue = amtRaw,
      minValue = 1.0,
      maxValue = 10_000_000.0,
      example = "2000",
    ).errorMessage
    reasonError = FormValidators.validateRequiredText(
      fieldLabel = reasonFieldLabel,
      value = rsn,
      minLength = 3,
      maxLength = 250,
      example = advanceReasonExample,
    ).errorMessage
    return amountError == null && reasonError == null
  }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.staff_request_advance)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          stringResource(R.string.staff_advance_intro, nextMonth),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = amountText,
          onValueChange = {
            val filtered = it.filter { c -> c.isDigit() || c == '.' }
            amountText = filtered
            if (hasSubmitted) validateAll(filtered, reason)
          },
          label = { Text(stringResource(R.string.staff_amount_label)) },
          isError = amountError != null,
          supportingText = { FieldValidationText(amountError) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(amountFocus),
        )
        OutlinedTextField(
          value = reason,
          onValueChange = {
            reason = it
            if (hasSubmitted) validateAll(amountText, it)
          },
          label = { Text(stringResource(R.string.staff_reason_label)) },
          placeholder = { Text(stringResource(R.string.staff_advance_reason_placeholder)) },
          isError = reasonError != null,
          supportingText = { FieldValidationText(reasonError) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(reasonFocus),
        )
        if (!submitError.isNullOrBlank()) FieldValidationText(errorMessage = submitError)
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting) return@Button
          hasSubmitted = true
          if (!validateAll(amountText, reason)) {
            if (amountError != null) runCatching { amountFocus.requestFocus() }
            else if (reasonError != null) runCatching { reasonFocus.requestFocus() }
            return@Button
          }
          isSubmitting = true
          submitError = null
          val amt = amountText.toDoubleOrNull() ?: 0.0
          onSubmit(
            Advance(
              employeeId = employeeId,
              employeeName = employeeName,
              amount = amt,
              recoveredAmount = 0.0,
              remainingBalance = amt,
              disbursementDate = currentDateIso(),
              recoveryMode = RecoveryMode.FULL_NEXT_PAYROLL.name,
              installmentAmount = amt,
              reason = reason.trim(),
            )
          ) { err ->
            isSubmitting = false
            if (err == null) onDismiss() else submitError = err
          }
        },
        enabled = !isSubmitting,
        shape = RoundedCornerShape(10.dp),
      ) {
        Text(stringResource(R.string.staff_send_request))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text(stringResource(R.string.staff_cancel)) } },
  )
}

@Composable
fun ReasonPromptDialog(
  title: String,
  subtitle: String,
  label: String,
  onDismiss: () -> Unit,
  /** Call `done(null)` on success, `done(message)` on failure: the dialog stays open and keeps the reason. */
  onConfirm: (reason: String, done: (String?) -> Unit) -> Unit,
) {
  var reason by remember { mutableStateOf("") }
  var reasonError by remember { mutableStateOf<String?>(null) }
  var saveError by remember { mutableStateOf<String?>(null) }
  var hasSubmitted by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  val reasonFocus = remember { FocusRequester() }
  val reasonFieldLabel = stringResource(R.string.staff_reason)
  val reasonExample = stringResource(R.string.staff_reject_reason_example)

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = reason,
          onValueChange = {
            reason = it
            if (hasSubmitted) {
              reasonError = FormValidators.validateRequiredText(
                fieldLabel = reasonFieldLabel,
                value = it,
                minLength = 3,
                maxLength = 250,
                example = reasonExample,
              ).errorMessage
            }
          },
          label = { Text(label) },
          isError = reasonError != null,
          supportingText = { FieldValidationText(reasonError) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(reasonFocus),
        )
        saveError?.let { FieldValidationText(it) }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting) return@Button
          hasSubmitted = true
          saveError = null
          val v = FormValidators.validateRequiredText(
            fieldLabel = reasonFieldLabel,
            value = reason,
            minLength = 3,
            maxLength = 250,
            example = reasonExample,
          )
          reasonError = v.errorMessage
          if (!v.isValid) {
            runCatching { reasonFocus.requestFocus() }
            return@Button
          }
          isSubmitting = true
          onConfirm(reason.trim()) { err ->
            isSubmitting = false
            saveError = err
          }
        },
        enabled = !isSubmitting,
        shape = RoundedCornerShape(10.dp),
      ) {
        Text(stringResource(if (isSubmitting) R.string.staff_saving else R.string.staff_confirm))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text(stringResource(R.string.staff_cancel)) } },
  )
}

@Composable
fun expenseStageLabel(status: String): String = when (status) {
  ExpenseStatus.PENDING_MANAGER.name -> stringResource(R.string.staff_stage_waiting_manager)
  ExpenseStatus.PENDING_OWNER.name -> stringResource(R.string.staff_stage_waiting_owner)
  ExpenseStatus.APPROVED.name -> stringResource(R.string.staff_stage_approved)
  ExpenseStatus.REIMBURSED.name -> stringResource(R.string.staff_stage_settled)
  ExpenseStatus.REJECTED.name -> stringResource(R.string.staff_stage_rejected)
  else -> status
}
