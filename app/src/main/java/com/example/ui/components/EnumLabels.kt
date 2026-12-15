package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.model.AdvanceTxType
import com.example.data.model.AttendanceApprovalStatus
import com.example.data.model.AttendanceStatus
import com.example.data.model.CustomSalaryField
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseSettlementType
import com.example.data.model.PaymentStatus
import com.example.data.model.PlanTier
import com.example.data.model.RecoveryMode
import com.example.data.model.WhatsAppStatus
import com.example.data.model.WorkspaceRole
import com.example.data.preferences.BuiltInFontOption
import com.example.data.preferences.BuiltInThemePreset
import com.example.data.preferences.FontSizePreset

// Screen text for enums. The model `label` stays for non-UI code (PDF, WhatsApp text, logs).

@Composable
fun WorkspaceRole.displayLabel(): String = stringResource(
  when (this) {
    WorkspaceRole.OWNER -> R.string.common_enum_role_owner
    WorkspaceRole.MANAGER -> R.string.common_enum_role_manager
    WorkspaceRole.STAFF -> R.string.common_enum_role_staff
  },
)

@Composable
fun PlanTier.displayLabel(): String = stringResource(
  when (this) {
    PlanTier.FREE -> R.string.common_enum_plan_free
    PlanTier.STARTER -> R.string.common_enum_plan_starter
    PlanTier.BUSINESS -> R.string.common_enum_plan_business
    PlanTier.ENTERPRISE -> R.string.common_enum_plan_enterprise
  },
)

@Composable
fun AttendanceStatus.displayLabel(): String = stringResource(
  when (this) {
    AttendanceStatus.PRESENT -> R.string.common_enum_attendance_present
    AttendanceStatus.ABSENT -> R.string.common_enum_attendance_absent
    AttendanceStatus.HALF_DAY -> R.string.common_enum_attendance_half_day
    AttendanceStatus.PAID_LEAVE -> R.string.common_enum_attendance_paid_leave
    AttendanceStatus.UNPAID_LEAVE -> R.string.common_enum_attendance_unpaid_leave
    AttendanceStatus.WEEKLY_OFF -> R.string.common_enum_attendance_weekly_off
    AttendanceStatus.HOLIDAY -> R.string.common_enum_attendance_holiday
  },
)

@Composable
fun AttendanceApprovalStatus.displayLabel(): String = stringResource(
  when (this) {
    AttendanceApprovalStatus.PENDING_APPROVAL -> R.string.common_enum_approval_pending
    AttendanceApprovalStatus.APPROVED -> R.string.common_enum_approval_approved
    AttendanceApprovalStatus.REJECTED -> R.string.common_enum_approval_rejected
  },
)

@Composable
fun RecoveryMode.displayLabel(): String = stringResource(
  when (this) {
    RecoveryMode.FULL_NEXT_PAYROLL -> R.string.common_enum_recovery_full_next
    RecoveryMode.FIXED_INSTALLMENT -> R.string.common_enum_recovery_fixed
    RecoveryMode.MANUAL -> R.string.common_enum_recovery_manual
  },
)

@Composable
fun AdvanceTxType.displayLabel(): String = stringResource(
  when (this) {
    AdvanceTxType.DISBURSEMENT -> R.string.common_enum_advance_tx_disbursed
    AdvanceTxType.PAYROLL_RECOVERY -> R.string.common_enum_advance_tx_payroll_recovery
    AdvanceTxType.MANUAL_REPAYMENT -> R.string.common_enum_advance_tx_manual_repayment
    AdvanceTxType.CARRY_FORWARD -> R.string.common_enum_advance_tx_carry_forward
  },
)

@Composable
fun ExpenseCategory.displayLabel(): String = stringResource(
  when (this) {
    ExpenseCategory.MISCELLANEOUS -> R.string.common_enum_category_miscellaneous
    ExpenseCategory.TRAVEL -> R.string.common_enum_category_travel
    ExpenseCategory.MATERIALS -> R.string.common_enum_category_materials
    ExpenseCategory.FOOD -> R.string.common_enum_category_food
    ExpenseCategory.FUEL -> R.string.common_enum_category_fuel
    ExpenseCategory.TOOLS -> R.string.common_enum_category_tools
    ExpenseCategory.OTHER -> R.string.common_enum_category_other
  },
)

@Composable
fun ExpenseSettlementType.displayLabel(): String = stringResource(
  when (this) {
    ExpenseSettlementType.REIMBURSE -> R.string.common_enum_settlement_reimburse
    ExpenseSettlementType.DEDUCT -> R.string.common_enum_settlement_deduct
  },
)

@Composable
fun CustomSalaryField.displayLabel(): String = stringResource(
  when (this) {
    CustomSalaryField.SALARY_RATE -> R.string.common_enum_field_salary_rate
    CustomSalaryField.PAYABLE_DAYS -> R.string.common_enum_field_payable_days
    CustomSalaryField.INCENTIVE -> R.string.common_enum_field_incentive
    CustomSalaryField.BONUS -> R.string.common_enum_field_bonus
    CustomSalaryField.EXPENSES -> R.string.common_enum_field_expenses
    CustomSalaryField.OTHER_ADDITIONS -> R.string.common_enum_field_other_additions
    CustomSalaryField.ADVANCE_RECOVERY -> R.string.common_enum_field_advance_recovery
    CustomSalaryField.LOAN_RECOVERY -> R.string.common_enum_field_loan_recovery
    CustomSalaryField.OTHER_DEDUCTIONS -> R.string.common_enum_field_other_deductions
  },
)

@Composable
fun PaymentStatus.displayLabel(): String = stringResource(
  when (this) {
    PaymentStatus.PENDING -> R.string.common_enum_payment_pending
    PaymentStatus.APPROVED -> R.string.common_enum_payment_approved
    PaymentStatus.PAID -> R.string.common_enum_payment_paid
    PaymentStatus.REVERSED -> R.string.common_enum_payment_reversed
  },
)

@Composable
fun WhatsAppStatus.displayLabel(): String = stringResource(
  when (this) {
    WhatsAppStatus.NOT_SENT -> R.string.common_enum_whatsapp_not_sent
    WhatsAppStatus.QUEUED -> R.string.common_enum_whatsapp_queued
    WhatsAppStatus.SENT -> R.string.common_enum_whatsapp_sent
    WhatsAppStatus.DELIVERED -> R.string.common_enum_whatsapp_delivered
    WhatsAppStatus.FAILED -> R.string.common_enum_whatsapp_failed
  },
)

@Composable
fun BuiltInThemePreset.displayLabel(): String = stringResource(
  when (this) {
    BuiltInThemePreset.FIELD_INK -> R.string.common_appearance_theme_field_ink
    BuiltInThemePreset.SYSTEM_AUTO -> R.string.common_appearance_theme_system_auto
    BuiltInThemePreset.QUIET_PAPER -> R.string.common_appearance_theme_quiet_paper
    BuiltInThemePreset.MIDNIGHT_GRAPHITE -> R.string.common_appearance_theme_midnight_graphite
    BuiltInThemePreset.WARM_SAND -> R.string.common_appearance_theme_warm_sand
    BuiltInThemePreset.FOREST_LEDGER -> R.string.common_appearance_theme_forest_ledger
    BuiltInThemePreset.OCEAN_SLATE -> R.string.common_appearance_theme_ocean_slate
    BuiltInThemePreset.HIGH_CONTRAST -> R.string.common_appearance_theme_high_contrast
  },
)

@Composable
fun BuiltInThemePreset.displaySubtitle(): String = stringResource(
  when (this) {
    BuiltInThemePreset.FIELD_INK -> R.string.common_appearance_theme_field_ink_subtitle
    BuiltInThemePreset.SYSTEM_AUTO -> R.string.common_appearance_theme_system_auto_subtitle
    BuiltInThemePreset.QUIET_PAPER -> R.string.common_appearance_theme_quiet_paper_subtitle
    BuiltInThemePreset.MIDNIGHT_GRAPHITE -> R.string.common_appearance_theme_midnight_graphite_subtitle
    BuiltInThemePreset.WARM_SAND -> R.string.common_appearance_theme_warm_sand_subtitle
    BuiltInThemePreset.FOREST_LEDGER -> R.string.common_appearance_theme_forest_ledger_subtitle
    BuiltInThemePreset.OCEAN_SLATE -> R.string.common_appearance_theme_ocean_slate_subtitle
    BuiltInThemePreset.HIGH_CONTRAST -> R.string.common_appearance_theme_high_contrast_subtitle
  },
)

@Composable
fun BuiltInFontOption.displayLabel(): String = stringResource(
  when (this) {
    BuiltInFontOption.DEFAULT_PLUS_JAKARTA -> R.string.common_appearance_font_jakarta
    BuiltInFontOption.ROBOTO -> R.string.common_appearance_font_roboto
    BuiltInFontOption.MERRIWEATHER -> R.string.common_appearance_font_merriweather
    BuiltInFontOption.NUNITO -> R.string.common_appearance_font_nunito
    BuiltInFontOption.JETBRAINS_MONO -> R.string.common_appearance_font_mono
  },
)

@Composable
fun BuiltInFontOption.displaySubtitle(): String = stringResource(
  when (this) {
    BuiltInFontOption.DEFAULT_PLUS_JAKARTA -> R.string.common_appearance_font_jakarta_style
    BuiltInFontOption.ROBOTO -> R.string.common_appearance_font_roboto_style
    BuiltInFontOption.MERRIWEATHER -> R.string.common_appearance_font_merriweather_style
    BuiltInFontOption.NUNITO -> R.string.common_appearance_font_nunito_style
    BuiltInFontOption.JETBRAINS_MONO -> R.string.common_appearance_font_mono_style
  },
)

@Composable
fun FontSizePreset.displayLabel(): String = stringResource(
  when (this) {
    FontSizePreset.SMALL -> R.string.common_appearance_text_size_small
    FontSizePreset.DEFAULT -> R.string.common_appearance_text_size_default
    FontSizePreset.LARGE -> R.string.common_appearance_text_size_large
    FontSizePreset.EXTRA_LARGE -> R.string.common_appearance_text_size_extra_large
  },
)
