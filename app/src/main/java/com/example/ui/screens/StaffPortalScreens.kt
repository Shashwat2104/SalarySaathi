package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.model.Advance
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseStatus
import com.example.data.model.RecoveryMode
import com.example.data.model.WorkspaceRole
import com.example.data.model.currentDateIso
import com.example.data.model.currentMonthKey
import com.example.data.model.currentTimeDisplay
import com.example.data.model.formatInr
import com.example.data.model.monthLabel
import com.example.data.model.nextMonthKey
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.CompanyWorkspaceData
import com.example.utils.LocationAndImageHelper
import com.example.utils.LocationCapture
import kotlinx.coroutines.launch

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
  ) -> Unit,
  onSubmitExpense: (Expense) -> Unit,
  onRequestAdvance: (Advance) -> Unit,
  onSignOut: () -> Unit,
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

  var showCompanyMenu by remember { mutableStateOf(false) }
  var selectedStatus by remember { mutableStateOf(AttendanceStatus.PRESENT.name) }
  var checkInTime by remember { mutableStateOf(currentTimeDisplay()) }
  var notes by remember { mutableStateOf("") }
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var selfieBase64 by remember { mutableStateOf<String?>(null) }
  var locationCapture by remember { mutableStateOf<LocationCapture?>(null) }
  var captureError by remember { mutableStateOf<String?>(null) }
  var isLocating by remember { mutableStateOf(false) }

  var showMiscExpenseSheet by remember { mutableStateOf(false) }
  var showAdvanceRequestDialog by remember { mutableStateOf(false) }

  val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture(),
  ) { success ->
    val uri = pendingCameraUri
    if (success && uri != null) {
      scope.launch {
        runCatching {
          LocationAndImageHelper.compressUriToBase64(context, uri)
        }.onSuccess { b64 ->
          selfieBase64 = b64
          checkInTime = currentTimeDisplay()
          captureError = null
        }.onFailure { err ->
          captureError = err.localizedMessage ?: "Failed to process selfie photo."
        }
      }
    }
  }

  fun fetchGpsNow() {
    isLocating = true
    captureError = null
    scope.launch {
      LocationAndImageHelper.fetchCurrentLocation(context)
        .onSuccess { cap ->
          locationCapture = cap
          checkInTime = currentTimeDisplay()
        }
        .onFailure { err ->
          captureError = err.localizedMessage ?: "Failed to get GPS location."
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
      fetchGpsNow()
    } else {
      captureError = "Location permission is required to verify attendance check-in."
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Top Header with Company Switcher & Role Badge
    item {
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
              .padding(4.dp)
              .testTag("staff_company_switcher"),
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Business, contentDescription = "Switch company", tint = MaterialTheme.colorScheme.primary)
              }
            }
            Spacer(Modifier.width(10.dp))
            Column {
              Text(
                company.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                "${data.myRole.label} • ${myEmployee?.employeeCode ?: userEmail}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
          Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
        }
      }
    }

    // Today's Selfie + GPS + Time Attendance Check-In Card
    item {
      ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text("Today's Attendance ($today)", style = MaterialTheme.typography.titleMedium)
              Text(
                if (data.myRole == WorkspaceRole.MANAGER) {
                  "Manager attendance is approved by another Manager or Owner."
                } else {
                  "Selfie, current GPS location & time are sent for same-day approval."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          if (todayRecord != null) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = when (todayRecord.approvalStatus) {
                AttendanceApprovalStatus.APPROVED.name -> MaterialTheme.colorScheme.secondaryContainer
                AttendanceApprovalStatus.REJECTED.name -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.tertiaryContainer
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    "Submitted (${todayRecord.status})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    todayRecord.approvalStatus.replace("_", " "),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                  )
                }
                if (!todayRecord.checkInTime.isNullOrBlank()) {
                  Text("Check-in Time: ${todayRecord.checkInTime}", style = MaterialTheme.typography.bodySmall)
                }
                if (!todayRecord.locationAddress.isNullOrBlank()) {
                  Text("Location: ${todayRecord.locationAddress}", style = MaterialTheme.typography.bodySmall)
                }
                if (!todayRecord.selfieBase64.isNullOrBlank()) {
                  PhotoThumbnail(
                    base64 = todayRecord.selfieBase64,
                    uriString = null,
                    contentDescription = "Submitted attendance selfie",
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(140.dp)
                      .clip(RoundedCornerShape(12.dp)),
                  )
                }
                if (!todayRecord.approvedByName.isNullOrBlank()) {
                  Text(
                    "Reviewed by: ${todayRecord.approvedByName}",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
                if (!todayRecord.rejectionReason.isNullOrBlank()) {
                  Text(
                    "Reason: ${todayRecord.rejectionReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                  )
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
                label = { Text("Full Day (Present)") },
                modifier = Modifier.weight(1f),
              )
              FilterChip(
                selected = selectedStatus == AttendanceStatus.HALF_DAY.name,
                onClick = { selectedStatus = AttendanceStatus.HALF_DAY.name },
                label = { Text("Half Day") },
                modifier = Modifier.weight(1f),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = {
                  val uri = LocationAndImageHelper.createSelfieCaptureUri(context)
                  pendingCameraUri = uri
                  cameraLauncher.launch(uri)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .testTag("capture_selfie_button"),
              ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (selfieBase64 == null) "Take Selfie" else "Retake Selfie", maxLines = 1)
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
                  .testTag("capture_location_button"),
              ) {
                if (isLocating) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                  Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(if (locationCapture == null) "Get Location" else "Refresh GPS", maxLines = 1)
              }
            }

            if (selfieBase64 != null) {
              PhotoThumbnail(
                base64 = selfieBase64,
                uriString = null,
                contentDescription = "Captured check-in selfie preview",
                modifier = Modifier
                  .fillMaxWidth()
                  .height(160.dp)
                  .clip(RoundedCornerShape(14.dp)),
              )
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                  Text("Time: $checkInTime ($today)", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                  Text(
                    locationCapture?.let { "${it.address} (${String.format("%.4f, %.4f", it.latitude, it.longitude)})" }
                      ?: "Tap 'Get Location' to attach live GPS coordinates",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
              }
            }

            if (!captureError.isNullOrBlank()) {
              Text(
                captureError!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }

            OutlinedTextField(
              value = notes,
              onValueChange = { notes = it },
              label = { Text("Worksite / Shift Note (Optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )

            Button(
              onClick = {
                val loc = locationCapture ?: return@Button
                val b64 = selfieBase64 ?: return@Button
                onApplyAttendance(
                  selectedStatus,
                  checkInTime,
                  loc.latitude,
                  loc.longitude,
                  loc.address,
                  b64,
                  notes.trim().takeIf { it.isNotEmpty() },
                )
              },
              enabled = myEmployee != null && selfieBase64 != null && locationCapture != null,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("apply_attendance_button"),
            ) {
              Text("Apply Today's Attendance")
            }
          }
        }
      }
    }

    // Staff Actions: Miscellaneous Expense + Advance Request
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ElevatedCard(
          onClick = { showMiscExpenseSheet = true },
          enabled = myEmployee != null,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("staff_apply_expense_card"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Receipt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Misc Expense", style = MaterialTheme.typography.titleSmall)
            Text(
              "Manager -> Owner -> This month's salary",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        ElevatedCard(
          onClick = { showAdvanceRequestDialog = true },
          enabled = myEmployee != null,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("staff_request_advance_card"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
            Text("Request Advance", style = MaterialTheme.typography.titleSmall)
            Text(
              "Owner approval -> Processed next month",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // My Submitted Expenses
    val myExpenses = data.expenses.filter {
      it.staffUid == data.currentUserId || (myEmployee != null && it.employeeId == myEmployee.id)
    }
    if (myExpenses.isNotEmpty()) {
      item { Text("My Expense Claims", style = MaterialTheme.typography.titleMedium) }
      items(myExpenses, key = { it.id }) { exp ->
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("${exp.category} • ${exp.description}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
              Text(formatInr(exp.amount), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold)
            }
            Text(
              "${exp.transactionDate} • ${expenseStageLabel(exp.status)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // My Advance Requests
    val myAdvances = data.advances.filter {
      it.staffUid == data.currentUserId || (myEmployee != null && it.employeeId == myEmployee.id)
    }
    if (myAdvances.isNotEmpty()) {
      item { Text("My Salary Advances", style = MaterialTheme.typography.titleMedium) }
      items(myAdvances, key = { it.id }) { adv ->
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(formatInr(adv.amount), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono), fontWeight = FontWeight.Bold)
              Text(adv.status.replace("_", " "), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Text(
              "Recovery starts: ${adv.recoveryStartMonth?.let { monthLabel(it) } ?: "Next month"} • Balance: ${formatInr(adv.remainingBalance)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // My Attendance History & Payslips
    val myAttendance = data.attendance.filter {
      it.staffUid == data.currentUserId || (myEmployee != null && it.employeeId == myEmployee.id)
    }
    if (myAttendance.isNotEmpty()) {
      item { Text("Recent Attendance History", style = MaterialTheme.typography.titleMedium) }
      items(myAttendance.take(10), key = { it.id }) { att ->
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${att.date} • ${att.status}", style = MaterialTheme.typography.titleSmall)
              if (!att.checkInTime.isNullOrBlank()) {
                Text("${att.checkInTime} • ${att.locationAddress ?: ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            Text(
              att.approvalStatus.replace("_", " "),
              style = MaterialTheme.typography.labelMedium,
              color = when (att.approvalStatus) {
                AttendanceApprovalStatus.APPROVED.name -> MaterialTheme.colorScheme.secondary
                AttendanceApprovalStatus.REJECTED.name -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
              },
            )
          }
        }
      }
    }

    if (data.payrollRecords.isNotEmpty()) {
      item { Text("My Payslips", style = MaterialTheme.typography.titleMedium) }
      items(data.payrollRecords, key = { it.id }) { rec ->
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(monthLabel(rec.periodKey), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(formatInr(rec.netPayable), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
            }
            Text(
              "Gross ${formatInr(rec.grossEarnings)} • Reimb +${formatInr(rec.reimbursements)} • Adv Ded -${formatInr(rec.advanceRecovery)} • ${rec.paymentStatus}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
      onSubmit = { exp ->
        onSubmitExpense(exp)
        showMiscExpenseSheet = false
      },
    )
  }

  if (showAdvanceRequestDialog && myEmployee != null) {
    StaffAdvanceRequestDialog(
      employeeId = myEmployee.id,
      employeeName = myEmployee.name,
      onDismiss = { showAdvanceRequestDialog = false },
      onSubmit = { adv ->
        onRequestAdvance(adv)
        showAdvanceRequestDialog = false
      },
    )
  }
}

@Composable
fun ManagerApprovalsScreen(
  data: CompanyWorkspaceData,
  onApproveAttendance: (AttendanceRecord) -> Unit,
  onRejectAttendance: (AttendanceRecord, String) -> Unit,
  onManagerApproveExpense: (Expense) -> Unit,
  onManagerRejectExpense: (Expense, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var tab by remember { mutableIntStateOf(0) } // 0 = Same-Day Attendance, 1 = Misc Expenses, 2 = Team
  var rejectAttTarget by remember { mutableStateOf<AttendanceRecord?>(null) }
  var rejectExpTarget by remember { mutableStateOf<Expense?>(null) }

  val pendingAtt = data.pendingAttendanceForApproval
  val pendingExp = data.pendingExpensesForMyReview

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
  ) {
    Spacer(Modifier.height(12.dp))
    Text("Manager Approvals", style = MaterialTheme.typography.headlineSmall)
    Text(
      "Approve other employees' & managers' same-day attendance and perform Step-1 expense review.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(10.dp))

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      SegmentedButton(
        selected = tab == 0,
        onClick = { tab = 0 },
        shape = SegmentedButtonDefaults.itemShape(0, 3),
      ) {
        Text("Attend (${pendingAtt.size})", maxLines = 1)
      }
      SegmentedButton(
        selected = tab == 1,
        onClick = { tab = 1 },
        shape = SegmentedButtonDefaults.itemShape(1, 3),
      ) {
        Text("Expenses (${pendingExp.size})", maxLines = 1)
      }
      SegmentedButton(
        selected = tab == 2,
        onClick = { tab = 2 },
        shape = SegmentedButtonDefaults.itemShape(2, 3),
      ) {
        Text("Team (${data.employees.size})", maxLines = 1)
      }
    }
    Spacer(Modifier.height(12.dp))

    LazyColumn(
      contentPadding = PaddingValues(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      when (tab) {
        0 -> {
          if (pendingAtt.isEmpty()) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  "No pending same-day attendance requests from other staff or managers right now.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(20.dp),
                )
              }
            }
          } else {
            items(pendingAtt, key = { it.id }) { rec ->
              PendingAttendanceApprovalCard(
                record = rec,
                onApprove = { onApproveAttendance(rec) },
                onReject = { rejectAttTarget = rec },
              )
            }
          }
        }

        1 -> {
          if (pendingExp.isEmpty()) {
            item {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  "No expenses awaiting Manager Step-1 approval.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(20.dp),
                )
              }
            }
          } else {
            items(pendingExp, key = { it.id }) { exp ->
              Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("${exp.employeeName} • ${exp.category}", style = MaterialTheme.typography.titleMedium)
                      Text("${exp.description} • ${exp.transactionDate}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(formatInr(exp.amount), style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                  }
                  PhotoThumbnail(
                    base64 = exp.receiptBase64,
                    uriString = exp.receiptUri,
                    contentDescription = "Expense bill receipt",
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(120.dp)
                      .clip(RoundedCornerShape(10.dp)),
                  )
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { rejectExpTarget = exp }, modifier = Modifier.weight(1f)) {
                      Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(4.dp))
                      Text("Reject")
                    }
                    Button(onClick = { onManagerApproveExpense(exp) }, modifier = Modifier.weight(1f)) {
                      Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(4.dp))
                      Text("Forward to Owner")
                    }
                  }
                }
              }
            }
          }
        }

        else -> {
          items(data.employees, key = { it.id }) { emp ->
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(emp.name, style = MaterialTheme.typography.titleMedium)
                  Text("${emp.employeeCode} • ${emp.role} • ${emp.mobile}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(emp.status, style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }
      }
    }
  }

  rejectAttTarget?.let { rec ->
    ReasonPromptDialog(
      title = "Reject Attendance",
      subtitle = "${rec.employeeName} (${rec.date})",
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
  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("pending_att_card_${record.employeeId}"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("${record.employeeName} (${record.submittedByRole})", style = MaterialTheme.typography.titleMedium)
          Text(
            "${record.date} • ${record.status} • Time: ${record.checkInTime ?: "N/A"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
          Text(
            "PENDING",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      if (!record.locationAddress.isNullOrBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
          Text(
            record.locationAddress + (if (record.latitude != null && record.longitude != null) " (${String.format("%.4f, %.4f", record.latitude, record.longitude)})" else ""),
            style = MaterialTheme.typography.bodySmall,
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
      }

      if (!record.notes.isNullOrBlank()) {
        Text("Note: ${record.notes}", style = MaterialTheme.typography.bodySmall)
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = onReject,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .weight(1f)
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
            .testTag("approve_att_button"),
        ) {
          Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Approve")
        }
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
  onSubmit: (Expense) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var category by remember { mutableStateOf(ExpenseCategory.MISCELLANEOUS.name) }
  var description by remember { mutableStateOf("") }
  var amountText by remember { mutableStateOf("") }
  var receiptBase64 by remember { mutableStateOf<String?>(null) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        runCatching {
          LocationAndImageHelper.compressUriToBase64(context, uri)
        }.onSuccess { b64 ->
          receiptBase64 = b64
        }
      }
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Submit Miscellaneous Expense", style = MaterialTheme.typography.headlineSmall)
      Text(
        "Approval flow: Manager (Step 1) -> Owner (Step 2) -> Reimbursed in ${monthLabel(currentMonthKey())} salary.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ExpenseCategory.entries.forEach { cat ->
          FilterChip(
            selected = category == cat.name,
            onClick = { category = cat.name },
            label = { Text(cat.label, maxLines = 1) },
          )
        }
      }

      OutlinedTextField(
        value = description,
        onValueChange = { description = it },
        label = { Text("Expense Description *") },
        placeholder = { Text("e.g. Site conveyance, hardware parts") },
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = amountText,
        onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
        label = { Text("Amount (₹) *") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      OutlinedButton(
        onClick = {
          photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(Icons.Default.AttachFile, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(if (receiptBase64 == null) "Attach Bill Photo (Optional)" else "Change Bill Photo")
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

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 20.dp),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = onDismiss) { Text("Cancel") }
        Button(
          onClick = {
            val amt = amountText.toDoubleOrNull() ?: 0.0
            onSubmit(
              Expense(
                employeeId = employeeId,
                employeeName = employeeName,
                category = category,
                description = description.trim(),
                amount = amt,
                transactionDate = currentDateIso(),
                receiptBase64 = receiptBase64,
                status = ExpenseStatus.PENDING_MANAGER.name,
              )
            )
          },
          enabled = description.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0.0,
        ) {
          Text("Submit Claim")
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
  onSubmit: (Advance) -> Unit,
) {
  var amountText by remember { mutableStateOf("") }
  var reason by remember { mutableStateOf("") }
  var recoveryMode by remember { mutableStateOf(RecoveryMode.FULL_NEXT_PAYROLL.name) }
  val nextMonth = remember { monthLabel(nextMonthKey(currentMonthKey())) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Request Salary Advance") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          "Sent directly to Company Owner. Once approved, recovery is processed in $nextMonth payroll.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
          label = { Text("Advance Amount (₹) *") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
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
          onValueChange = { reason = it },
          label = { Text("Reason *") },
          placeholder = { Text("e.g. Medical or family travel") },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val amt = amountText.toDoubleOrNull() ?: 0.0
          onSubmit(
            Advance(
              employeeId = employeeId,
              employeeName = employeeName,
              amount = amt,
              recoveredAmount = 0.0,
              remainingBalance = amt,
              disbursementDate = currentDateIso(),
              recoveryMode = recoveryMode,
              installmentAmount = amt,
              reason = reason.trim(),
            )
          )
        },
        enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0.0 && reason.isNotBlank(),
      ) {
        Text("Request Owner")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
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
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(subtitle, style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it },
          label = { Text(label) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(reason.trim()) }, enabled = reason.isNotBlank()) {
        Text("Confirm")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

fun expenseStageLabel(status: String): String = when (status) {
  ExpenseStatus.PENDING_MANAGER.name -> "Step 1: Waiting Manager"
  ExpenseStatus.PENDING_OWNER.name -> "Step 2: Waiting Owner"
  ExpenseStatus.APPROVED.name -> "Approved for Payroll"
  ExpenseStatus.REIMBURSED.name -> "Reimbursed"
  ExpenseStatus.REJECTED.name -> "Rejected"
  else -> status
}
