package com.example

import com.example.data.model.Company
import com.example.ui.viewmodel.selectionReady
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A user owns company A and works in company B. The role of the wrong company must never show first. */
class RoleSelectionTest {
  private val a = listOf(Company(id = "A"))
  private val b = listOf(Company(id = "B"))

  @Test
  fun coldStartWaitsForTheOwnedList() {
    assertFalse(selectionReady(owned = null, joined = b, membershipsLoaded = true, pickedId = null))
    assertTrue(selectionReady(owned = a, joined = null, membershipsLoaded = false, pickedId = null))
  }

  @Test
  fun reloadWaitsForThePickedCompany() {
    assertFalse(selectionReady(owned = a, joined = null, membershipsLoaded = true, pickedId = "B"))
    assertTrue(selectionReady(owned = a, joined = b, membershipsLoaded = true, pickedId = "B"))
  }

  @Test
  fun aRemovedCompanyOrNoCompanyDoesNotWaitForever() {
    assertTrue(selectionReady(owned = a, joined = emptyList(), membershipsLoaded = true, pickedId = "B"))
    assertTrue(selectionReady(owned = emptyList(), joined = emptyList(), membershipsLoaded = true, pickedId = null))
  }

  @Test
  fun staffWithoutAnOwnCompanyIsReadyWhenBothListsAreLoaded() {
    assertTrue(selectionReady(owned = emptyList(), joined = b, membershipsLoaded = true, pickedId = null))
  }
}
