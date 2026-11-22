package com.example.ai

import com.example.data.model.Company
import com.example.data.model.Employee
import com.example.data.model.EmploymentType
import com.example.data.model.WorkspaceRole
import com.example.ui.viewmodel.CompanyWorkspaceData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AiBotGatewayTest {

  @Test
  fun webDiscoveryParsers_filterFreeTextModelsCorrectly() {
    val pollinationsJson = """
      [
        {"name":"openai","description":"GPT Free Open","maxInputChars":32000,"tier":"anonymous","output_modalities":["text"]},
        {"name":"flux","description":"Image gen","maxInputChars":2000,"tier":"anonymous","output_modalities":["image"]},
        {"name":"premium-seed","description":"Seed tier","tier":"seed","output_modalities":["text"]}
      ]
    """.trimIndent()
    val pollModels = WebFreeModelDiscovery.parsePollinationsModelsJson(pollinationsJson)
    assertEquals(1, pollModels.size)
    assertEquals("openai", pollModels.first().id)
    assertFalse(pollModels.first().requiresApiKey)
    assertEquals(WebFreeModelDiscovery.POLLINATIONS_CHAT_URL, pollModels.first().apiUrl)

    val openRouterJson = """
      {
        "data": [
          {"id":"meta-llama/llama-3.3-70b-instruct:free","name":"Llama 3.3 Free","context_length":65536,"pricing":{"prompt":"0","completion":"0"}},
          {"id":"openai/gpt-4o","name":"GPT-4o Paid","context_length":128000,"pricing":{"prompt":"0.000005","completion":"0.000015"}}
        ]
      }
    """.trimIndent()
    val orModels = WebFreeModelDiscovery.parseOpenRouterFreeModelsJson(openRouterJson)
    assertEquals(1, orModels.size)
    assertEquals("meta-llama/llama-3.3-70b-instruct:free", orModels.first().id)
    assertEquals(65536, orModels.first().contextLength)
  }

  @Test
  fun contextSnapshot_roundtripsJson_andBuildsHandoffPrompt() {
    val original = ModelContextSnapshot(
      sourceModelId = "gemini-3.8-flash",
      rollingSummary = "Discussing Sharma Builders staff and October diesel expenses.",
      pendingFacts = listOf("Need Raju mobile number"),
      appliedActions = listOf("Added branch Sector 62 Site"),
      recentTurns = listOf("user" to "Add Raju Kumar daily wage 750", "assistant" to "Ready to add Raju."),
      totalTokenEstimate = 840,
    )
    val json = original.toJsonString()
    val restored = ModelContextSnapshot.fromJsonString(json)
    assertNotNull(restored)
    assertEquals(original.sourceModelId, restored!!.sourceModelId)
    assertEquals(original.rollingSummary, restored.rollingSummary)
    assertEquals(original.appliedActions, restored.appliedActions)
    assertEquals(original.recentTurns, restored.recentTurns)

    val block = restored.buildHandoffPromptBlock()
    assertTrue(block.contains("gemini-3.8-flash"))
    assertTrue(block.contains("Sharma Builders"))
    assertTrue(block.contains("Added branch Sector 62 Site"))
    assertTrue(block.contains("Add Raju Kumar daily wage 750"))
  }

  @Test
  fun parseBotReplyJson_extractsActionFromFencedThirdPartyWebJson() {
    val fencedReply = """
      Here is the extracted record:
      ```json
      {
        "replyText": "Prepared ₹450 fuel expense for Ramesh.",
        "updatedContextSummary": "User logging Ramesh diesel bill ₹450.",
        "pendingFacts": [],
        "actions": [
          {
            "type": "ADD_EXPENSE",
            "title": "Add ₹450 Fuel Expense",
            "summary": "Ramesh Kumar • FUEL • ₹450",
            "missingFields": [],
            "employeeName": "Ramesh Kumar",
            "expenseCategory": "FUEL",
            "amount": 450.0,
            "description": "Generator diesel"
          }
        ]
      }
      ```
    """.trimIndent()

    val decoded = AiBotGateway().parseBotReplyJson(
      rawText = fencedReply,
      fallbackModelId = "openai",
      previousSnapshot = ModelContextSnapshot(),
      userPrompt = "Add ₹450 fuel expense for Ramesh",
    )
    assertEquals("Prepared ₹450 fuel expense for Ramesh.", decoded.replyText)
    assertEquals(1, decoded.actions.size)
    val action = decoded.actions.first()
    assertEquals(BotActionType.ADD_EXPENSE, action.type)
    assertEquals("450.0", action.params["amount"])
    assertEquals("FUEL", action.params["expenseCategory"])
    assertTrue(action.missingFields.isEmpty())
  }

  @Test
  fun thresholdReached_discoversFreeWebModel_switchesAutomatically_andKeepsContextForNextModel() = runBlocking {
    var capturedSystemInstructions = ""
    var capturedModelId = ""

    val webCandidate = FreeWebModelCandidate(
      id = "mistral-free-web",
      displayName = "Mistral Free Web",
      provider = "Pollinations Web",
      apiUrl = WebFreeModelDiscovery.POLLINATIONS_CHAT_URL,
      sourceCatalogUrl = WebFreeModelDiscovery.POLLINATIONS_MODELS_URL,
      contextLength = 32_000,
      requiresApiKey = false,
    )

    val gateway = AiBotGateway(
      webDiscoveryProvider = {
        WebDiscoveryResult(
          candidates = listOf(webCandidate),
          sourcesQueried = listOf(WebFreeModelDiscovery.POLLINATIONS_MODELS_URL),
        )
      },
      customModelInvoker = { modelSpec, systemInstructions, _, _, _ ->
        capturedModelId = modelSpec.id
        capturedSystemInstructions = systemInstructions
        """
          {
            "replyText": "Continuing cleanly on ${modelSpec.id}: prepared ₹600 advance for Suresh.",
            "updatedContextSummary": "Added Raju ₹750 wage earlier; now preparing ₹600 advance for Suresh.",
            "pendingFacts": [],
            "actions": [
              {
                "type": "ADD_ADVANCE",
                "title": "Give ₹600 advance to Suresh",
                "summary": "Suresh • ₹600 • FULL_NEXT_PAYROLL",
                "missingFields": [],
                "employeeName": "Suresh",
                "amount": 600.0
              }
            ]
          }
        """.trimIndent()
      },
    )

    val previousSnapshot = ModelContextSnapshot(
      sourceModelId = AiModelSpec.GEMINI_PRIMARY.id,
      rollingSummary = "Added Raju Kumar at ₹750/day earlier in session.",
      appliedActions = listOf("Added Raju Kumar (EMP-001, DAILY)"),
      recentTurns = listOf("user" to "Add employee Raju 750/day", "assistant" to "Added Raju Kumar."),
      totalTokenEstimate = 320,
    )

    val sessionAtThreshold = AiBotSessionState(
      activeModel = AiModelSpec.GEMINI_PRIMARY,
      requestThreshold = 3,
      requestsOnActiveModel = 3, // Threshold reached!
      preferWebDiscoveryOnSwitch = true,
      contextSnapshot = previousSnapshot,
    )

    val workspace = CompanyWorkspaceData(
      currentUserId = "owner_1",
      myRole = WorkspaceRole.OWNER,
      selectedCompany = Company(id = "comp_1", userId = "owner_1", name = "Sharma Builders"),
      employees = listOf(Employee(id = "e1", name = "Suresh", employmentType = EmploymentType.DAILY.name, joiningDate = "2026-01-01", dailyWage = 800.0)),
    )

    val result = gateway.sendMessageWithRouting(
      userPrompt = "Also give 600 advance to Suresh",
      attachedBitmap = null,
      workspaceData = workspace,
      sessionState = sessionAtThreshold,
    )

    assertEquals("mistral-free-web", capturedModelId)
    assertEquals("mistral-free-web", result.activeModel.id)
    assertEquals(ModelBackendType.WEB_FREE_ENDPOINT, result.activeModel.backendType)
    assertEquals(1, result.requestsUsedOnActiveModel)
    assertNotNull(result.handoffEvent)
    assertEquals(AiModelSpec.GEMINI_PRIMARY.id, result.handoffEvent!!.fromModelId)
    assertEquals("mistral-free-web", result.handoffEvent!!.toModelId)

    // Verify next web model received previous model's carried summary & applied actions
    assertTrue(capturedSystemInstructions.contains("CARRIED CONTEXT FROM PREVIOUS MODEL (gemini-3.8-flash)"))
    assertTrue(capturedSystemInstructions.contains("Added Raju Kumar at ₹750/day earlier in session."))
    assertTrue(capturedSystemInstructions.contains("Added Raju Kumar (EMP-001, DAILY)"))
    assertTrue(result.parsedActions.any { it.type == BotActionType.ADD_ADVANCE })
  }

  @Test
  fun quota429Failure_triggersAutomaticFailoverToWebFreeModelWithContext() = runBlocking {
    var calls = 0
    val webCandidate = FreeWebModelCandidate(
      id = "qwen-free-web",
      displayName = "Qwen Free Web",
      provider = "Pollinations Web",
      apiUrl = WebFreeModelDiscovery.POLLINATIONS_CHAT_URL,
      sourceCatalogUrl = WebFreeModelDiscovery.POLLINATIONS_MODELS_URL,
      contextLength = 32_000,
      requiresApiKey = false,
    )

    val gateway = AiBotGateway(
      webDiscoveryProvider = {
        WebDiscoveryResult(listOf(webCandidate), listOf(WebFreeModelDiscovery.POLLINATIONS_MODELS_URL))
      },
      customModelInvoker = { modelSpec, _, _, _, _ ->
        calls += 1
        if (modelSpec.id == AiModelSpec.GEMINI_PRIMARY.id) {
          throw IllegalStateException("HTTP 429 RESOURCE_EXHAUSTED: Gemini quota threshold exceeded")
        }
        """{"replyText":"Handled via ${modelSpec.id}","updatedContextSummary":"Failover kept context.","pendingFacts":[],"actions":[]}"""
      },
    )

    val initialState = AiBotSessionState(
      activeModel = AiModelSpec.GEMINI_PRIMARY,
      requestThreshold = 10,
      requestsOnActiveModel = 1,
      contextSnapshot = ModelContextSnapshot(
        sourceModelId = AiModelSpec.GEMINI_PRIMARY.id,
        rollingSummary = "Earlier discussed March site attendance.",
      ),
    )

    val result = gateway.sendMessageWithRouting(
      userPrompt = "Add new branch Delhi West",
      attachedBitmap = null,
      workspaceData = CompanyWorkspaceData(currentUserId = "owner_1", myRole = WorkspaceRole.OWNER),
      sessionState = initialState,
    )

    assertEquals(2, calls)
    assertEquals("qwen-free-web", result.activeModel.id)
    assertNotNull(result.handoffEvent)
    assertTrue(result.handoffEvent!!.reason.contains("failover from", ignoreCase = true))
    assertEquals("Earlier discussed March site attendance.", result.handoffEvent!!.carriedSummary)
  }

  @Test
  fun jarvisPrompt_enforcesAppOnlyScope_andParsesMultiStepStaffAndSalaryWorkflow() = runBlocking {
    var capturedPrompt = ""
    val gateway = AiBotGateway(
      customModelInvoker = { _, systemInstructions, _, _, _ ->
        capturedPrompt = systemInstructions
        """
          {
            "replyText": "Automating onboarding for Raju Kumar, marking today's attendance, and calculating November salary payroll.",
            "updatedContextSummary": "Onboarded Raju ₹800/day, marked present, calculated Nov salary.",
            "pendingFacts": [],
            "actions": [
              {
                "type": "ADD_EMPLOYEE",
                "title": "Add Raju Kumar",
                "summary": "DAILY • ₹800/day",
                "missingFields": [],
                "employeeName": "Raju Kumar",
                "employmentType": "DAILY",
                "dailyWage": 800.0
              },
              {
                "type": "MARK_ATTENDANCE",
                "title": "Mark Raju Present",
                "summary": "PRESENT today",
                "missingFields": [],
                "employeeName": "Raju Kumar",
                "attendanceStatus": "PRESENT"
              },
              {
                "type": "CALCULATE_PAYROLL",
                "title": "Calculate Nov 2026 Salary",
                "summary": "Draft payroll for all active staff",
                "missingFields": [],
                "periodKey": "2026-11"
              },
              {
                "type": "MARK_SALARY_PAID",
                "title": "Pay via UPI",
                "summary": "Record UPI payout",
                "missingFields": [],
                "employeeName": "Raju Kumar",
                "periodKey": "2026-11",
                "paymentMethod": "UPI"
              }
            ]
          }
        """.trimIndent()
      },
    )

    val workspace = CompanyWorkspaceData(
      currentUserId = "owner_1",
      myRole = WorkspaceRole.OWNER,
      selectedCompany = Company(
        id = "comp_1",
        userId = "owner_1",
        name = "Sharma Constructions",
        joinCode = "SS1234",
        defaultWorkingDaysPerMonth = 26,
      ),
      selectedMonthKey = "2026-11",
    )

    val result = gateway.sendMessageWithRouting(
      userPrompt = "Add Raju 800 daily wage, mark present and calculate Nov salary",
      attachedBitmap = null,
      workspaceData = workspace,
      sessionState = AiBotSessionState(),
    )

    assertTrue(capturedPrompt.contains("SalarySaathi Jarvis"))
    assertTrue(capturedPrompt.contains("exclusively for SalarySaathi"))
    assertTrue(capturedPrompt.contains("Sharma Constructions"))
    assertTrue(capturedPrompt.contains("SS1234"))
    assertEquals(4, result.parsedActions.size)
    assertEquals(BotActionType.ADD_EMPLOYEE, result.parsedActions[0].type)
    assertEquals(BotActionType.MARK_ATTENDANCE, result.parsedActions[1].type)
    assertEquals(BotActionType.CALCULATE_PAYROLL, result.parsedActions[2].type)
    assertEquals("2026-11", result.parsedActions[2].params["periodKey"])
    assertEquals(BotActionType.MARK_SALARY_PAID, result.parsedActions[3].type)
    assertEquals("UPI", result.parsedActions[3].params["paymentMethod"])
  }

  @Test
  fun autoBestModelScoring_ranksStrongestFreeWebModelFirst_andDemotesFailedModels() {
    val weak = FreeWebModelCandidate(
      id = "tiny-chat",
      displayName = "Tiny Chat",
      provider = "Pollinations Web",
      apiUrl = WebFreeModelDiscovery.POLLINATIONS_CHAT_URL,
      sourceCatalogUrl = WebFreeModelDiscovery.POLLINATIONS_MODELS_URL,
      contextLength = 8_000,
      requiresApiKey = false,
    )
    val strong = FreeWebModelCandidate(
      id = "openai-large",
      displayName = "GPT-4o Multilingual",
      provider = "Pollinations Web",
      apiUrl = WebFreeModelDiscovery.POLLINATIONS_CHAT_URL,
      sourceCatalogUrl = WebFreeModelDiscovery.POLLINATIONS_MODELS_URL,
      contextLength = 128_000,
      requiresApiKey = false,
      description = "Strong multilingual reasoning and JSON output",
    )
    val mid = FreeWebModelCandidate(
      id = "qwen-2.5",
      displayName = "Qwen 2.5 Instruct",
      provider = "Pollinations Web",
      apiUrl = WebFreeModelDiscovery.POLLINATIONS_CHAT_URL,
      sourceCatalogUrl = WebFreeModelDiscovery.POLLINATIONS_MODELS_URL,
      contextLength = 64_000,
      requiresApiKey = false,
    )

    val ranked = WebFreeModelDiscovery.rankCandidates(listOf(weak, mid, strong))
    assertEquals("openai-large", ranked.first().id)
    assertTrue(ranked[0].qualityScore > ranked[1].qualityScore)
    assertTrue(ranked[1].qualityScore > ranked[2].qualityScore)

    // When openai-large fails in session, qwen-2.5 automatically rises to #1
    val rankedAfterFailure = WebFreeModelDiscovery.rankCandidates(
      listOf(weak, mid, strong),
      penalizedModelIds = setOf("openai-large"),
    )
    assertEquals("qwen-2.5", rankedAfterFailure.first().id)
  }

  @Test
  fun regionalLanguageInstruction_andFullInAppOperations_parseCleanly() = runBlocking {
    var capturedSystemPrompt = ""
    val gateway = AiBotGateway(
      customModelInvoker = { _, sys, _, _, _ ->
        capturedSystemPrompt = sys
        """
          {
            "replyText": "राजू का खर्च स्वीकृत किया, रेज़रपे लाइव मोड चालू किया और पुराना डेटा सुरक्षित रखते हुए स्टाफ हटाया।",
            "updatedContextSummary": "Approved expense, switched Razorpay mode, archived staff keeping history.",
            "pendingFacts": [],
            "actions": [
              {
                "type": "REVIEW_EXPENSE",
                "title": "Approve Raju Expense",
                "summary": "Approve pending claim",
                "missingFields": [],
                "employeeName": "Raju",
                "approve": true
              },
              {
                "type": "DELETE_EMPLOYEE",
                "title": "Archive Mohan (Keep History)",
                "summary": "Keep previous finance records",
                "missingFields": [],
                "employeeName": "Mohan",
                "keepFinancialHistory": true
              },
              {
                "type": "SWITCH_RAZORPAY_MODE",
                "title": "Switch Razorpay to LIVE",
                "summary": "Enable live payouts",
                "missingFields": [],
                "razorpayEnvironment": "LIVE"
              }
            ]
          }
        """.trimIndent()
      },
    )

    val result = gateway.sendMessageWithRouting(
      userPrompt = "राजू का खर्च अप्रूव करो, मोहन को डिलीट करो लेकिन पुराना हिसाब रखो, और रेज़रपे लाइव करो",
      attachedBitmap = null,
      workspaceData = CompanyWorkspaceData(currentUserId = "owner_1", myRole = WorkspaceRole.OWNER),
      sessionState = AiBotSessionState(selectedLanguageTag = JarvisLanguage.HINDI.localeTag),
    )

    assertTrue(capturedSystemPrompt.contains("Hindi"))
    assertTrue(capturedSystemPrompt.contains("DELETE_EMPLOYEE"))
    assertTrue(capturedSystemPrompt.contains("SWITCH_RAZORPAY_MODE"))
    assertEquals(3, result.parsedActions.size)
    assertEquals(BotActionType.REVIEW_EXPENSE, result.parsedActions[0].type)
    assertEquals("true", result.parsedActions[0].params["approve"])
    assertEquals(BotActionType.DELETE_EMPLOYEE, result.parsedActions[1].type)
    assertEquals("true", result.parsedActions[1].params["keepFinancialHistory"])
    assertEquals(BotActionType.SWITCH_RAZORPAY_MODE, result.parsedActions[2].type)
    assertEquals("LIVE", result.parsedActions[2].params["razorpayEnvironment"])
  }

  @Test
  fun attendanceCalendarHelpers_resolveGreenBlueRedGreyAndDateRoundTrip() {
    val iso = "2026-11-22"
    val millis = com.example.ui.components.isoDateToUtcMillis(iso)
    assertNotNull(millis)
    assertEquals(iso, com.example.ui.components.utcMillisToIsoDate(millis!!))

    assertEquals("09:30 AM", com.example.ui.components.formatHourMinuteToDisplay(9, 30))
    assertEquals(
      com.example.ui.components.CalendarDayTone.NOT_FILLED,
      com.example.ui.components.resolveDayTone(emptyList(), singleEmployeeMode = true),
    )
    assertEquals(
      com.example.ui.components.CalendarDayTone.PRESENT,
      com.example.ui.components.resolveDayTone(
        listOf(com.example.data.model.AttendanceRecord(status = "PRESENT", approvalStatus = "APPROVED")),
        singleEmployeeMode = true,
      ),
    )
    assertEquals(
      com.example.ui.components.CalendarDayTone.HALF_DAY,
      com.example.ui.components.resolveDayTone(
        listOf(com.example.data.model.AttendanceRecord(status = "HALF_DAY", approvalStatus = "APPROVED")),
        singleEmployeeMode = true,
      ),
    )
    assertEquals(
      com.example.ui.components.CalendarDayTone.ABSENT,
      com.example.ui.components.resolveDayTone(
        listOf(com.example.data.model.AttendanceRecord(status = "ABSENT", approvalStatus = "APPROVED")),
        singleEmployeeMode = true,
      ),
    )
  }

  @Test
  fun firebaseAppCheckInvalidToken_autoFailsOverToFreeWebModel_andStaysHealthyOnNextTurn() = runBlocking {
    val invokedModels = mutableListOf<String>()
    val webCandidate = FreeWebModelCandidate(
      id = "openai-fast",
      displayName = "OpenAI Fast Free",
      provider = "Pollinations Web",
      apiUrl = WebFreeModelDiscovery.POLLINATIONS_CHAT_URL,
      sourceCatalogUrl = WebFreeModelDiscovery.POLLINATIONS_MODELS_URL,
      contextLength = 32_000,
      requiresApiKey = false,
    )

    val gateway = AiBotGateway(
      webDiscoveryProvider = {
        WebDiscoveryResult(listOf(webCandidate), listOf(WebFreeModelDiscovery.POLLINATIONS_MODELS_URL))
      },
      customModelInvoker = { modelSpec, _, _, _, _ ->
        invokedModels += modelSpec.id
        if (modelSpec.backendType == ModelBackendType.FIREBASE_AI_LOGIC) {
          throw IllegalStateException("Firebase App Check token is invalid.")
        }
        """
          {
            "replyText": "गोविंद को ₹500/दिन और ₹30 OT के साथ जोड़ने के लिए तैयार है।",
            "updatedContextSummary": "Adding Govind at ₹500/day with ₹30/hr OT.",
            "pendingFacts": [],
            "actions": [
              {
                "type": "ADD_EMPLOYEE",
                "title": "Add Govind",
                "summary": "Govind • DAILY • ₹500/day • OT ₹30/hr",
                "missingFields": ["mobile", "department", "designation"],
                "employeeName": "Govind",
                "employmentType": "DAILY",
                "dailyWage": 500.0,
                "overtimeHourlyRate": 30.0
              }
            ]
          }
        """.trimIndent()
      },
    )

    val turn1 = gateway.sendMessageWithRouting(
      userPrompt = "Govind ko add karo ₹500 per din aur OT ₹30",
      attachedBitmap = null,
      workspaceData = CompanyWorkspaceData(currentUserId = "owner_1", myRole = WorkspaceRole.OWNER),
      sessionState = AiBotSessionState(
        activeModel = AiModelSpec.GEMINI_PRIMARY,
        autoSelectBestModel = true,
      ),
    )

    assertEquals("openai-fast", turn1.activeModel.id)
    assertEquals(ModelBackendType.WEB_FREE_ENDPOINT, turn1.activeModel.backendType)
    assertNotNull(turn1.handoffEvent)
    assertEquals(1, turn1.parsedActions.size)
    // Optional fields (mobile, department, designation) must be stripped when name + dailyWage exist
    assertTrue(
      "Expected optional fields to be sanitized, got: ${turn1.parsedActions.first().missingFields}",
      turn1.parsedActions.first().missingFields.isEmpty(),
    )

    // Turn 2: Even if sessionState is still pointing at Firebase Gemini, Jarvis should route directly
    // to healthy free web model without hitting Firebase App Check again.
    val turn2 = gateway.sendMessageWithRouting(
      userPrompt = "Govind ka mobile number hai 993 430 9053",
      attachedBitmap = null,
      workspaceData = CompanyWorkspaceData(currentUserId = "owner_1", myRole = WorkspaceRole.OWNER),
      sessionState = AiBotSessionState(
        activeModel = AiModelSpec.GEMINI_PRIMARY,
        autoSelectBestModel = true,
        contextSnapshot = turn1.updatedContextSnapshot,
        discoveredWebModels = turn1.discoveredWebModels,
      ),
    )

    assertEquals("openai-fast", turn2.activeModel.id)
    // Firebase AI Logic was only tried once (on turn 1) and never retried on turn 2
    assertEquals(1, invokedModels.count { it == AiModelSpec.GEMINI_PRIMARY.id || it == AiModelSpec.GEMINI_FREE_LITE.id })
  }

  @Test
  fun selfieImageCompression_decodesFileAndUriWithoutThrowing() = runBlocking {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val file = com.example.utils.LocationAndImageHelper.createSelfieCaptureFile(context)
    val bmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
    bmp.eraseColor(android.graphics.Color.BLUE)
    file.outputStream().use { out ->
      bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
    }
    bmp.recycle()

    val fromFile = com.example.utils.LocationAndImageHelper.compressFileToBase64(file)
    assertTrue(fromFile.isNotBlank())

    val fileUri = android.net.Uri.fromFile(file)
    val fromUri = com.example.utils.LocationAndImageHelper.compressUriToBase64(context, fileUri)
    assertTrue(fromUri.isNotBlank())
  }
}
