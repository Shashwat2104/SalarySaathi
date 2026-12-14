package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBusiness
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
import androidx.compose.material.icons.outlined.Palette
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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
import com.example.ui.components.ClockTimePickerField
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.MinimalSectionHeader
import com.example.ui.components.PillTone
import com.example.ui.components.expenseSettlementLine
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.example.domain.FormValidators
import com.example.ui.components.FieldValidationText
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.utils.AppErrorHandler
import com.example.utils.LocationAndImageHelper
import com.example.utils.LocationCapture
import com.example.utils.PayslipPdfGenerator
import com.example.utils.WhatsAppDeliveryHelper
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

private const val TAG = "StaffPortal"

private fun humanize(name: String): String =
  name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }

private fun attendanceLabel(name: String): String =
  AttendanceStatus.values().firstOrNull { it.name == name }?.label ?: humanize(name)

private fun categoryLabel(name: String): String =
  ExpenseCategory.values().firstOrNull { it.name == name }?.label ?: humanize(name)

private fun roleLabel(name: String): String =
  WorkspaceRole.values().firstOrNull { it.name == name }?.label ?: humanize(name)

private fun paymentLabel(name: String): String =
  PaymentStatus.values().firstOrNull { it.name == name }?.label ?: humanize(name)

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
  onOpenRegisterCompany: () -> Unit,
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
  onOpenAppearanceSettings: () -> Unit = {},
  onSignOut: () -> Unit,
  requestedTabEvent: Pair<Int, Long>? = null,
  notificationBell: @Composable () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val company = data.selectedCompany ?: return
  val myEmployee = data.myEmployee
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val today = remember { currentDateIso() }
  val todayRecord = remember(data.attendance, today, myEmployee) {
    data.attendance.firstOrNull {
      it.date == today && (it.staffUid == data.currentUserId || (myEmployee != null && it.employeeId == myEmployee.id))
    }
  }

  var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Check-In, 1 = Requests, 2 = History
  LaunchedEffect(requestedTabEvent) {
    requestedTabEvent?.let { (targetTab, _) ->
      activeTab = targetTab.coerceIn(0, 2)
    }
  }
  var showCompanyMenu by remember { mutableStateOf(false) }
  var selectedStatus by rememberSaveable { mutableStateOf(AttendanceStatus.PRESENT.name) }
  var checkInTime by rememberSaveable { mutableStateOf(currentTimeDisplay()) }
  var notes by rememberSaveable { mutableStateOf("") }
  var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
  var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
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
          checkInTime = currentTimeDisplay()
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
          checkInTime = currentTimeDisplay()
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
    val uri = pendingCameraUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
    val filePath = pendingCameraFilePath
    val returnedUri = result.data?.data
    val thumbBitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      result.data?.getParcelableExtra("data", Bitmap::class.java)
    } else {
      @Suppress("DEPRECATION")
      result.data?.extras?.get("data") as? Bitmap
    }
    if (result.resultCode == Activity.RESULT_OK) {
      scope.launch {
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
          if (uri != null) {
            LocationAndImageHelper.compressUriToBase64(context, uri)
          } else {
            throw it
          }
        }.recoverCatching {
          if (returnedUri != null) {
            LocationAndImageHelper.compressUriToBase64(context, returnedUri)
          } else {
            throw it
          }
        }.recoverCatching {
          if (thumbBitmap != null) {
            LocationAndImageHelper.compressBitmapToBase64(thumbBitmap)
          } else {
            throw it
          }
        }
        encoded.onSuccess { b64 ->
          selfieBase64 = b64
          checkInTime = currentTimeDisplay()
          captureError = null
        }.onFailure { err ->
          Log.w(TAG, "Camera photo failed", err)
          captureError = "The camera photo could not be saved. Tap Retake or pick a photo from your gallery."
        }
      }
    } else if (result.resultCode != Activity.RESULT_CANCELED) {
      captureError = "Camera returned an error. Retrying quick camera mode..."
      runCatching { cameraPreviewFallbackLauncher.launch(null) }
    }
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
          checkInTime = currentTimeDisplay()
        }
        .onFailure { err ->
          Log.w(TAG, "Location failed", err)
          captureError = (err as? IllegalStateException)?.message
            ?: "Could not get your location. Check that Location is turned on and try again."
        }
      isLocating = false
    }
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
            .clickable { showCompanyMenu = true }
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
                contentDescription = "Switch company",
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
              "${data.myRole.label} • ${myEmployee?.employeeCode ?: userEmail}",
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
            text = { Text("Join Another Company") },
            leadingIcon = { Icon(Icons.Default.GroupAdd, contentDescription = null) },
            onClick = {
              showCompanyMenu = false
              onOpenJoinCompany()
            },
          )
          DropdownMenuItem(
            text = { Text("Register My Own Company") },
            leadingIcon = { Icon(Icons.Default.AddBusiness, contentDescription = null) },
            onClick = {
              showCompanyMenu = false
              onOpenRegisterCompany()
            },
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        notificationBell()
        IconButton(
          onClick = onOpenAppearanceSettings,
          modifier = Modifier.testTag("appearance_settings_button"),
        ) {
          Icon(
            Icons.Outlined.Palette,
            contentDescription = "Appearance and help settings",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
          Icon(
            Icons.AutoMirrored.Filled.Logout,
            contentDescription = "Sign out",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    Spacer(Modifier.height(10.dp))

    // Clean 3-Tab Switch so staff never face an overwhelming vertical wall
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      SegmentedButton(
        selected = activeTab == 0,
        onClick = { activeTab = 0 },
        shape = SegmentedButtonDefaults.itemShape(0, 3),
      ) {
        Text("Check-In", maxLines = 1)
      }
      SegmentedButton(
        selected = activeTab == 1,
        onClick = { activeTab = 1 },
        shape = SegmentedButtonDefaults.itemShape(1, 3),
      ) {
        Text("Requests", maxLines = 1)
      }
      SegmentedButton(
        selected = activeTab == 2,
        onClick = { activeTab = 2 },
        shape = SegmentedButtonDefaults.itemShape(2, 3),
      ) {
        Text("History", maxLines = 1)
      }
    }

    Spacer(Modifier.height(14.dp))

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      when (activeTab) {
        0 -> {
          item {
            MinimalCard(contentPadding = 16.dp) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Today's Attendance", style = MaterialTheme.typography.titleMedium)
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
                  "Manager attendance is approved by another Manager or Owner."
                } else {
                  "Attach a selfie and live GPS location for same-day approval."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              if (myEmployee == null) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.errorContainer,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    "Your account is not linked to an employee profile yet. Ask your Company Owner to link your profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                  )
                }
              }

              if (todayRecord != null && !reapplyingRejected) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                      "Status: ${attendanceLabel(todayRecord.status)}",
                      style = MaterialTheme.typography.titleSmall,
                    )
                    if (!todayRecord.checkInTime.isNullOrBlank()) {
                      Text(
                        "Check-in: ${todayRecord.checkInTime}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (!todayRecord.locationAddress.isNullOrBlank()) {
                      Text(
                        "Location: ${todayRecord.locationAddress}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (!todayRecord.selfieBase64.isNullOrBlank()) {
                      PhotoThumbnail(
                        base64 = todayRecord.selfieBase64,
                        uriString = null,
                        contentDescription = "Submitted attendance selfie",
                        modifier = Modifier
                          .fillMaxWidth()
                          .height(150.dp)
                          .clip(RoundedCornerShape(12.dp)),
                      )
                    }
                    if (!todayRecord.approvedByName.isNullOrBlank()) {
                      Text(
                        "Reviewed by ${todayRecord.approvedByName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (!todayRecord.rejectionReason.isNullOrBlank()) {
                      Text(
                        "Reason: ${todayRecord.rejectionReason}",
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
                        Text("Re-apply Attendance")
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
                    label = { Text("Full Day") },
                    modifier = Modifier.weight(1f),
                  )
                  FilterChip(
                    selected = selectedStatus == AttendanceStatus.HALF_DAY.name,
                    onClick = { selectedStatus = AttendanceStatus.HALF_DAY.name },
                    label = { Text("Half Day") },
                    modifier = Modifier.weight(1f),
                  )
                }

                Text(
                  "Why we ask: the camera takes your check-in selfie and location confirms where you checked in. Both are used only for attendance.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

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
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .testTag("capture_selfie_button"),
                  ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (selfieBase64 == null) "Take Selfie" else "Retake", maxLines = 1)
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
                    Text(if (locationCapture == null) "Get GPS" else "Refresh", maxLines = 1)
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

                ClockTimePickerField(
                  value = checkInTime,
                  onTimeSelected = { checkInTime = it },
                  label = "Check-in Time",
                  testTagName = "staff_checkin_time_picker",
                  modifier = Modifier.fillMaxWidth(),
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
                      locationCapture?.let { "${it.address} (${String.format("%.4f, %.4f", it.latitude, it.longitude)})" }
                        ?: "Tap 'Get GPS' to attach live location",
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
                  label = { Text("Shift / Site Note (Optional)") },
                  singleLine = true,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth(),
                )

                val submitBlocker = when {
                  myEmployee == null -> "Your account is not linked to an employee profile yet."
                  selfieBase64 == null -> "Take a selfie first."
                  locationCapture == null -> "Waiting for location. Tap Get GPS."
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
                      checkInTime,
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
                  Text(if (reapplyingRejected) "Re-submit Attendance" else "Submit Attendance")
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
                Text("Claim Expense", style = MaterialTheme.typography.titleSmall)
                Text(
                  "Reimbursed in salary",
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
                Text("Request Advance", style = MaterialTheme.typography.titleSmall)
                Text(
                  "Recovered next month",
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
                title = "No requests yet",
                subtitle = "Submit an expense claim or salary advance using the cards above.",
              )
            }
          }

          if (myExpenses.isNotEmpty()) {
            item { MinimalSectionHeader("My Expense Claims") }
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
                  Text(
                    "${if (exp.isDeduction) "-" else "+"}${formatInr(exp.amount)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = if (exp.isDeduction) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                  )
                }
                if (!exp.rejectionReason.isNullOrBlank()) {
                  Text(
                    "Reason: ${exp.rejectionReason}",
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
            item { MinimalSectionHeader("My Salary Advances") }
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
                  "Recovery: ${adv.recoveryStartMonth?.let { monthLabel(it) } ?: "Next month"} • Balance ${formatInr(adv.remainingBalance)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AdvanceHistoryList(advTx)
              }
            }
          }
        }

        else -> {
          item { MinimalSectionHeader("Attendance Calendar") }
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
            item { MinimalSectionHeader("Recent Check-Ins") }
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
                        "Selfie removed after 7-day retention",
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

          if (data.payrollRecords.isNotEmpty()) {
            item { MinimalSectionHeader("My Payslips") }
            items(data.payrollRecords, key = { it.id }) { rec ->
              val advSummary = remember(rec, myAdvances, data.advanceTransactions) {
                DocumentBranding.advanceSummaryForRecord(rec, myAdvances, data.advanceTransactions)
              }
              MinimalCard(contentPadding = 14.dp) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(monthLabel(rec.periodKey), style = MaterialTheme.typography.titleSmall)
                  Text(
                    formatInr(rec.netPayable),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                  )
                }
                Text(
                  buildString {
                    append("Gross ${formatInr(rec.grossEarnings)}")
                    if (rec.reimbursements > 0.0) append(" • Reimbursement +${formatInr(rec.reimbursements)}")
                    if (rec.expenseDeductions > 0.0) append(" • Expense deductions -${formatInr(rec.expenseDeductions)}")
                    if (rec.advanceRecovery > 0.0) append(" • Advance recovery -${formatInr(rec.advanceRecovery)}")
                    append(" • ${paymentLabel(rec.paymentStatus)}")
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (advSummary.hasContent) {
                  Text(
                    "Advance balance after slip: ${formatInr(advSummary.remainingBalanceAfter)}" +
                      (advSummary.deductionDate?.let { " (deducted ${formatIsoDateForDisplay(it)})" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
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
                      pdfError = "Could not open the payslip. Check that a PDF viewer app is installed and try again."
                    }
                  },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("staff_view_payslip_pdf_${rec.periodKey}"),
                ) {
                  Text("View Branded Payslip PDF")
                }
                if (pdfError != null) FieldValidationText(errorMessage = pdfError)
              }
            }
          }
        }
      }
    }
  }

  if (showMiscExpenseSheet && myEmployee != null) {
    StaffMiscExpenseSheet(
      employeeId = myEmployee.id,
      employeeName = myEmployee.name,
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
}

@Composable
fun ManagerApprovalsScreen(
  data: CompanyWorkspaceData,
  onApproveAttendance: (AttendanceRecord, (String?) -> Unit) -> Unit,
  onRejectAttendance: (AttendanceRecord, String) -> Unit,
  onManagerApproveExpense: (Expense) -> Unit,
  onManagerRejectExpense: (Expense, String) -> Unit,
  onApproveSalary: (PayrollRecord, (String?) -> Unit) -> Unit,
  notificationBell: @Composable () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var tab by rememberSaveable { mutableIntStateOf(0) } // 0 = Same-Day Attendance, 1 = Misc Expenses, 2 = Salary, 3 = Team
  var rejectAttTarget by remember { mutableStateOf<AttendanceRecord?>(null) }
  var rejectExpTarget by remember { mutableStateOf<Expense?>(null) }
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
      title = "Approvals",
      subtitle = "Review team check-ins, Step-1 expense claims and draft salaries.",
      trailing = { notificationBell() },
    )
    Spacer(Modifier.height(12.dp))

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      SegmentedButton(
        selected = tab == 0,
        onClick = { tab = 0 },
        shape = SegmentedButtonDefaults.itemShape(0, 4),
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("Attend (${pendingAtt.size})", maxLines = 2, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
      }
      SegmentedButton(
        selected = tab == 1,
        onClick = { tab = 1 },
        shape = SegmentedButtonDefaults.itemShape(1, 4),
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("Expenses (${pendingExp.size})", maxLines = 2, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
      }
      SegmentedButton(
        selected = tab == 2,
        onClick = { tab = 2 },
        shape = SegmentedButtonDefaults.itemShape(2, 4),
        modifier = Modifier.heightIn(min = 48.dp).testTag("manager_salary_tab"),
      ) {
        Text("Salary (${pendingSalaries.size})", maxLines = 2, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
      }
      SegmentedButton(
        selected = tab == 3,
        onClick = { tab = 3 },
        shape = SegmentedButtonDefaults.itemShape(3, 4),
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("Team (${data.employees.size})", maxLines = 2, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
      }
    }
    Spacer(Modifier.height(14.dp))

    LazyColumn(
      contentPadding = PaddingValues(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      when (tab) {
        0 -> {
          if (pendingAtt.isEmpty()) {
            item {
              MinimalEmptyState(
                icon = Icons.Default.EventAvailable,
                title = "All caught up",
                subtitle = "No pending same-day attendance requests from your team right now.",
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
                title = "No pending expenses",
                subtitle = "All team expense claims have been reviewed.",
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
                    contentDescription = "Expense bill receipt",
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(120.dp)
                      .clip(RoundedCornerShape(10.dp)),
                  )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  OutlinedButton(
                    onClick = { rejectExpTarget = exp },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reject")
                  }
                  Button(
                    onClick = { onManagerApproveExpense(exp) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Forward")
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
                title = "No salaries to approve",
                subtitle = "Draft salaries of the staff assigned to you appear here after the owner generates them.",
              )
            }
          } else {
            items(pendingSalaries, key = { it.id }) { rec ->
              MinimalCard(contentPadding = 14.dp, modifier = Modifier.testTag("salary_approval_${rec.employeeCode}")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(rec.employeeName, style = MaterialTheme.typography.titleSmall)
                    Text(
                      "${monthLabel(rec.periodKey)} • ${rec.payableDays} payable days" + if (rec.isCustom) " • Custom" else "",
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
                if (!rec.explanationSummary.isNullOrBlank()) {
                  Text(
                    rec.explanationSummary,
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
                  Text("Approve")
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
                    "${emp.employeeCode} • ${emp.role} • ${emp.mobile}",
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
      title = "Approve attendance?",
      message = "Approve ${rec.employeeName}'s ${attendanceLabel(rec.status)} attendance for ${formatIsoDateForDisplay(rec.date)}?",
      confirmLabel = "Approve",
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
      title = "Approve salary?",
      message = "Approve ${rec.employeeName}'s salary of ${formatInr(rec.netPayable)} for ${monthLabel(rec.periodKey)}?",
      confirmLabel = "Approve",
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
      title = "Reject Attendance",
      subtitle = "${rec.employeeName} (${formatIsoDateForDisplay(rec.date)})",
      label = "Rejection Reason *",
      onDismiss = { rejectAttTarget = null },
      onConfirm = { reason ->
        onRejectAttendance(rec, reason)
        rejectAttTarget = null
      },
    )
  }

  rejectExpTarget?.let { exp ->
    ReasonPromptDialog(
      title = "Reject Expense",
      subtitle = "${exp.employeeName} • ${formatInr(exp.amount)}",
      label = "Rejection Reason *",
      onDismiss = { rejectExpTarget = null },
      onConfirm = { reason ->
        onManagerRejectExpense(exp, reason)
        rejectExpTarget = null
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
          "${formatIsoDateForDisplay(record.date)} • ${attendanceLabel(record.status)} • ${record.checkInTime ?: "No time recorded"}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      StatusPill(text = "Pending", tone = PillTone.WARNING)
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
          record.locationAddress + (if (record.latitude != null && record.longitude != null) " (${String.format("%.4f, %.4f", record.latitude, record.longitude)})" else ""),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (!record.selfieBase64.isNullOrBlank()) {
      PhotoThumbnail(
        base64 = record.selfieBase64,
        uriString = null,
        contentDescription = "${record.employeeName} attendance selfie",
        modifier = Modifier
          .fillMaxWidth()
          .height(170.dp)
          .clip(RoundedCornerShape(12.dp)),
      )
    } else if (record.selfieDeletedAt != null) {
      Text(
        "Selfie auto-deleted after 7-day retention (attendance record preserved)",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (!record.notes.isNullOrBlank()) {
      Text(
        "Note: ${record.notes}",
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
        Text("Reject")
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
        Text("Approve")
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StaffMiscExpenseSheet(
  employeeId: String,
  employeeName: String,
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
  var pendingCameraFilePath by remember { mutableStateOf<String?>(null) }
  var pendingCameraUriString by remember { mutableStateOf<String?>(null) }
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
    if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
    val uri = pendingCameraUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
    val filePath = pendingCameraFilePath
    val returnedUri = result.data?.data
    val thumbBitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      result.data?.getParcelableExtra("data", Bitmap::class.java)
    } else {
      @Suppress("DEPRECATION")
      result.data?.extras?.get("data") as? Bitmap
    }
    compressingReceipt = true
    scope.launch {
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
        if (returnedUri != null) LocationAndImageHelper.compressUriToBase64(context, returnedUri) else throw it
      }.recoverCatching {
        if (thumbBitmap != null) LocationAndImageHelper.compressBitmapToBase64(thumbBitmap) else throw it
      }
      encoded.onSuccess { b64 ->
        receiptBase64 = b64
        receiptError = null
      }.onFailure { err ->
        receiptError = AppErrorHandler.handle("capture bill photo", err, "StaffExpenseSheet").message
      }
      compressingReceipt = false
    }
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
          receiptError = "Camera is unavailable on this device. Choose a photo from Gallery instead."
        }
      }
    }.onFailure {
      runCatching { cameraPreviewFallback.launch(null) }.onFailure {
        receiptError = "Camera is unavailable on this device. Choose a photo from Gallery instead."
      }
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      launchBillCamera()
    } else {
      receiptError = "Camera permission is needed to snap a bill photo. You can still attach from Gallery."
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
      Text("Claim Expense", style = MaterialTheme.typography.headlineSmall)
      Text(
        "Your Manager and then the Owner review this claim. It is settled in your salary as you choose below.",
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
            label = { Text(cat.label, maxLines = 1) },
          )
        }
      }

      ExpenseSettlementPicker(
        settlementType = settlementType,
        onSettlementTypeChange = { settlementType = it },
        settleThisMonth = settleThisMonth,
        onSettleThisMonthChange = { settleThisMonth = it },
      )

      OutlinedTextField(
        value = description,
        onValueChange = {
          description = it
          if (hasSubmitted) {
            fieldErrors = FormValidators.validateExpenseForm(true, it, amountText).fieldErrors
          }
        },
        label = { Text("Description *") },
        placeholder = { Text("e.g. Site conveyance, hardware parts") },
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
          label = { Text("Amount (₹) *") },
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
          label = "Date",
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
          Text("Snap Bill")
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
        ) { Text("Cancel") }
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
              isSubmitting -> "Submitting..."
              else -> "Submit Claim"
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
  var requestDate by rememberSaveable { mutableStateOf(currentDateIso()) }
  var recoveryMode by rememberSaveable { mutableStateOf(RecoveryMode.FULL_NEXT_PAYROLL.name) }
  var submitError by remember { mutableStateOf<String?>(null) }
  var amountError by remember { mutableStateOf<String?>(null) }
  var reasonError by remember { mutableStateOf<String?>(null) }
  var hasSubmitted by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  val amountFocus = remember { FocusRequester() }
  val reasonFocus = remember { FocusRequester() }
  val nextMonth = remember { monthLabel(nextMonthKey(currentMonthKey())) }

  fun validateAll(amtRaw: String, rsn: String): Boolean {
    amountError = FormValidators.validatePositiveAmount(
      fieldLabel = "Advance Amount",
      rawValue = amtRaw,
      minValue = 1.0,
      maxValue = 10_000_000.0,
      example = "2000",
    ).errorMessage
    reasonError = FormValidators.validateRequiredText(
      fieldLabel = "Reason",
      value = rsn,
      minLength = 3,
      maxLength = 250,
      example = "Medical or family travel",
    ).errorMessage
    return amountError == null && reasonError == null
  }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    title = { Text("Request Advance") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          "Sent to Company Owner. Recovered in $nextMonth payroll once approved.",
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
          label = { Text("Amount (₹) *") },
          isError = amountError != null,
          supportingText = { FieldValidationText(amountError) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .focusRequester(amountFocus),
        )
        CalendarDatePickerField(
          value = requestDate,
          onDateSelected = { requestDate = it },
          label = "Request Date",
          testTagName = "staff_advance_date_picker",
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf(RecoveryMode.FULL_NEXT_PAYROLL, RecoveryMode.FIXED_INSTALLMENT).forEach { mode ->
            FilterChip(
              selected = recoveryMode == mode.name,
              onClick = { recoveryMode = mode.name },
              label = { Text(mode.label, maxLines = 1) },
            )
          }
        }
        OutlinedTextField(
          value = reason,
          onValueChange = {
            reason = it
            if (hasSubmitted) validateAll(amountText, it)
          },
          label = { Text("Reason *") },
          placeholder = { Text("e.g. Medical or family travel") },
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
              disbursementDate = requestDate.ifBlank { currentDateIso() },
              recoveryMode = recoveryMode,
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
        Text("Send Request")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") } },
  )
}

@Composable
fun ReasonPromptDialog(
  title: String,
  subtitle: String,
  label: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var reason by remember { mutableStateOf("") }
  var reasonError by remember { mutableStateOf<String?>(null) }
  var hasSubmitted by remember { mutableStateOf(false) }
  var isSubmitting by remember { mutableStateOf(false) }
  val reasonFocus = remember { FocusRequester() }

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
                fieldLabel = "Reason",
                value = it,
                minLength = 3,
                maxLength = 250,
                example = "Missing receipt",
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
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (isSubmitting) return@Button
          hasSubmitted = true
          val v = FormValidators.validateRequiredText(
            fieldLabel = "Reason",
            value = reason,
            minLength = 3,
            maxLength = 250,
            example = "Missing receipt",
          )
          reasonError = v.errorMessage
          if (!v.isValid) {
            runCatching { reasonFocus.requestFocus() }
            return@Button
          }
          isSubmitting = true
          onConfirm(reason.trim())
        },
        enabled = !isSubmitting,
        shape = RoundedCornerShape(10.dp),
      ) {
        Text("Confirm")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") } },
  )
}

fun expenseStageLabel(status: String): String = when (status) {
  ExpenseStatus.PENDING_MANAGER.name -> "Waiting Manager"
  ExpenseStatus.PENDING_OWNER.name -> "Waiting Owner"
  ExpenseStatus.APPROVED.name -> "Approved"
  ExpenseStatus.REIMBURSED.name -> "Settled in salary"
  ExpenseStatus.REJECTED.name -> "Rejected"
  else -> status
}
