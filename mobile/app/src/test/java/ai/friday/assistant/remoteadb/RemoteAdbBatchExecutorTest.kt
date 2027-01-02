package ai.friday.assistant.remoteadb

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAdbBatchExecutorTest {
    private class FakeTransport : RemoteAdbTransport {
        val events = mutableListOf<String>()
        var current = snapshot("a", emptySet())
        var nextAfterTap: RemoteAdbUiSnapshot? = null
        var nextAfterType: RemoteAdbUiSnapshot? = null
        var failTap = false
        var swipeStarted: CompletableDeferred<Unit>? = null
        var swipeGate: CompletableDeferred<Unit>? = null

        override suspend fun launchApp(packageName: String) {
            events += "launch:$packageName"
            current = current.copy(packageName = packageName, treeSha256 = hash("b"))
        }

        override suspend fun snapshot(): RemoteAdbUiSnapshot {
            events += "snapshot"
            return current
        }

        override suspend fun screenshot(): ByteArray {
            events += "screenshot"
            return byteArrayOf(1, 2, 3)
        }

        override suspend fun openUrl(url: String) {
            events += "open:$url"
            current = snapshot("0", setOf("Ready"), browserHost = java.net.URI(url).host)
        }

        override suspend fun tap(x: Int, y: Int) {
            events += "tap:$x,$y"
            if (!failTap) nextAfterTap?.let { current = it }
        }

        override suspend fun type(text: String) {
            events += "type:$text"
            nextAfterType?.let { current = it }
        }

        override suspend fun pressEnter() {
            events += "enter"
            current = termuxSnapshot("termux-after", setOf("Builder prompt submitted"))
        }

        override suspend fun swipe(startX: Int, startY: Int, endX: Int, endY: Int, durationMs: Int) {
            events += "swipe"
            swipeStarted?.complete(Unit)
            swipeGate?.await()
            current = snapshot("b", setOf("Scrolled"))
        }

        override suspend fun back() {
            events += "back"
            current = snapshot("c", setOf("Previous screen"))
        }
    }

    @Test fun termuxSubmitRequiresSeparateOwnerGrantAndTermuxAppScope() = runBlocking {
        val disabledTransport = FakeTransport().apply {
            current = termuxSnapshot("termux-before", setOf("Builder prompt"))
        }
        val disabled = RemoteAdbBatchExecutor(
            disabledTransport,
            approvedPackages = setOf(RemoteAdbAppScopePolicy.TERMUX_PACKAGE),
            termuxCommandExecutionEnabled = false
        ).execute(listOf(RemoteAdbStep.TermuxType("friday-builder task test"), RemoteAdbStep.TermuxSubmit))
        assertEquals("failed", disabled.status)
        assertEquals("remote_adb_termux_command_execution_not_owner_approved", disabled.receipts.single().failureCode)
        assertFalse(disabledTransport.events.contains("enter"))

        val unapprovedTransport = FakeTransport().apply {
            current = termuxSnapshot("termux-before", setOf("Builder prompt"))
        }
        val unapproved = RemoteAdbBatchExecutor(
            unapprovedTransport,
            approvedPackages = setOf(RemoteAdbAppScopePolicy.DEFAULT_PACKAGE),
            termuxCommandExecutionEnabled = true
        ).execute(listOf(RemoteAdbStep.TermuxType("friday-builder task test"), RemoteAdbStep.TermuxSubmit))
        assertEquals("failed", unapproved.status)
        assertEquals("remote_adb_app_not_owner_approved", unapproved.receipts.single().failureCode)
        assertFalse(unapprovedTransport.events.contains("enter"))

        val enabledTransport = FakeTransport().apply {
            current = termuxSnapshot("termux-before", setOf("Builder prompt"))
            nextAfterType = termuxSnapshot("termux-typed", setOf("Builder prompt typed"))
        }
        val enabled = RemoteAdbBatchExecutor(
            enabledTransport,
            approvedPackages = setOf(RemoteAdbAppScopePolicy.TERMUX_PACKAGE),
            termuxCommandExecutionEnabled = true
        ).execute(listOf(RemoteAdbStep.TermuxType("friday-builder task test"), RemoteAdbStep.TermuxSubmit))
        assertEquals("completed", enabled.status)
        assertEquals("submitted_unverified", enabled.receipts.last().status)
        assertEquals(listOf("snapshot", "type:friday-builder task test", "snapshot", "snapshot", "enter", "snapshot"), enabledTransport.events)
    }

    @Test fun termuxTypingRequiresFocusedTerminalView() = runBlocking {
        val transport = FakeTransport().apply {
            current = termuxSnapshot("termux-before", setOf("Builder prompt")).copy(
                nodes = listOf(RemoteAdbUiNode(
                    index = 0, className = "com.termux.view.TerminalView",
                    left = 0, top = 0, right = 500, bottom = 900, focused = false
                ))
            )
        }
        val result = RemoteAdbBatchExecutor(
            transport,
            approvedPackages = setOf(RemoteAdbAppScopePolicy.TERMUX_PACKAGE),
            termuxCommandExecutionEnabled = true
        ).execute(listOf(RemoteAdbStep.TermuxType("friday-builder task test"), RemoteAdbStep.TermuxSubmit))
        assertEquals("failed", result.status)
        assertEquals("remote_adb_termux_terminal_not_focused", result.receipts.single().failureCode)
        assertFalse(transport.events.any { it.startsWith("type:") })
    }

    @Test fun termuxTypingCannotBeDispatchedWithoutAnAdjacentSubmit() = runBlocking {
        val transport = FakeTransport().apply {
            current = termuxSnapshot("termux-before", setOf("Builder prompt"))
        }
        val result = RemoteAdbBatchExecutor(
            transport,
            approvedPackages = setOf(RemoteAdbAppScopePolicy.TERMUX_PACKAGE),
            termuxCommandExecutionEnabled = true
        ).execute(listOf(RemoteAdbStep.TermuxType("friday-builder task test")))
        assertEquals("failed", result.status)
        assertEquals("remote_adb_termux_type_must_precede_submit", result.receipts.single().failureCode)
        assertFalse(transport.events.any { it.startsWith("type:") })
    }

    @Test fun termuxSubmitRequiresTermuxToBeForeground() = runBlocking {
        val transport = FakeTransport()
        val result = RemoteAdbBatchExecutor(
            transport,
            approvedPackages = setOf(RemoteAdbAppScopePolicy.TERMUX_PACKAGE),
            termuxCommandExecutionEnabled = true
        ).execute(listOf(RemoteAdbStep.TermuxType("friday-builder task test"), RemoteAdbStep.TermuxSubmit))
        assertEquals("failed", result.status)
        assertEquals("remote_adb_termux_not_foreground", result.receipts.single().failureCode)
        assertFalse(transport.events.any { it.startsWith("type:") })
        assertFalse(transport.events.contains("enter"))
    }

    @Test fun batchRunsInOrderAndReturnsOnlyAfterAllStepsComplete() = runBlocking {
        val transport = FakeTransport()
        transport.nextAfterTap = snapshot("b", setOf("Prompt"))
        transport.nextAfterType = snapshot("c", setOf("Prompt"), focusedLength = 5)
        val executor = RemoteAdbBatchExecutor(transport)

        val result = executor.execute(listOf(
            RemoteAdbStep.Snapshot,
            RemoteAdbStep.Tap(20, 30, hash("a"), expectedVisibleTextAfter = "Prompt"),
            RemoteAdbStep.Type("hello", hash("b"), expectedFocusedInputLengthAfter = 5)
        ))

        assertEquals("completed", result.status)
        assertEquals(3, result.completedSteps)
        assertNull(result.failedStepIndex)
        assertEquals(true, result.receipts.all { it.elapsedMs >= 0 })
        assertEquals(listOf(
            "snapshot", "snapshot", "tap:20,30", "snapshot", "snapshot", "type:hello", "snapshot"
        ), transport.events)
    }

    @Test fun stopsAtFirstFailedPostconditionAndDoesNotRunLaterSteps() = runBlocking {
        val transport = FakeTransport().apply { failTap = true }
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.Tap(1, 2, hash("a"), expectedVisibleTextAfter = "Prompt"),
            RemoteAdbStep.Back(hash("a"), expectedVisibleTextAfter = "Previous screen")
        ))

        assertEquals("failed", result.status)
        assertEquals(0, result.completedSteps)
        assertEquals(0, result.failedStepIndex)
        assertEquals("remote_adb_visible_text_postcondition_failed", result.receipts.last().failureCode)
        assertEquals(0, transport.events.count { it == "back" })
    }

    @Test fun staleTreePreconditionPreventsTheTap() = runBlocking {
        val transport = FakeTransport()
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            // A different valid SHA-256-shaped tree hash, not a non-hex label.
            RemoteAdbStep.Tap(1, 2, hash("b"), expectedVisibleTextAfter = "Prompt")
        ))

        assertEquals("failed", result.status)
        assertEquals("remote_adb_tree_precondition_stale", result.receipts.single().failureCode)
        assertEquals(0, transport.events.count { it.startsWith("tap:") })
    }

    @Test fun screenshotIsReturnedAsOneShotPayload() = runBlocking {
        val result = RemoteAdbBatchExecutor(FakeTransport()).execute(listOf(RemoteAdbStep.Screenshot))
        assertEquals("completed", result.status)
        assertNotNull(result.receipts.single().screenshotBase64)
        assertNull(result.receipts.single().uiTree)
    }


    @Test fun screenshotAndHierarchyNeverDuplicateLargePayloadsInOneBatch() = runBlocking {
        val beforeScreenshot = RemoteAdbBatchExecutor(FakeTransport()).execute(listOf(
            RemoteAdbStep.Snapshot,
            RemoteAdbStep.Screenshot
        ))
        assertEquals("completed", beforeScreenshot.status)
        assertNull(beforeScreenshot.receipts[0].uiTree)
        assertNotNull(beforeScreenshot.receipts[1].screenshotBase64)

        val afterScreenshot = RemoteAdbBatchExecutor(FakeTransport()).execute(listOf(
            RemoteAdbStep.Screenshot,
            RemoteAdbStep.Snapshot
        ))
        assertEquals("completed", afterScreenshot.status)
        assertNotNull(afterScreenshot.receipts[0].screenshotBase64)
        assertNull(afterScreenshot.receipts[1].uiTree)
    }

    @Test fun passwordInputCannotReceiveTypedText() = runBlocking {
        val password = RemoteAdbUiNode(
            index = 0, className = "android.widget.EditText",
            resourceId = "com.android.chrome:id/password",
            left = 0, top = 0, right = 100, bottom = 60,
            editable = true, focused = true, password = true
        )
        val transport = FakeTransport().apply {
            current = snapshot("a", emptySet(), focusedLength = 0, nodes = listOf(password))
        }
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.Type("not-a-real-secret", hash("a"), expectedFocusedInputLengthAfter = 16)
        ))
        assertEquals("failed", result.status)
        assertEquals("remote_adb_password_input_blocked", result.receipts.single().failureCode)
        assertEquals(0, transport.events.count { it.startsWith("type:") })
    }

    @Test fun passwordFieldCannotBeTapped() = runBlocking {
        val password = RemoteAdbUiNode(
            index = 0, className = "android.widget.EditText",
            resourceId = "com.android.chrome:id/password",
            left = 0, top = 0, right = 100, bottom = 60,
            clickable = true, editable = true, focused = true, password = true
        )
        val transport = FakeTransport().apply {
            current = snapshot("a", emptySet(), nodes = listOf(password))
        }
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.Tap(20, 20, hash("a"), expectedVisibleTextAfter = "Submitted")
        ))
        assertEquals("failed", result.status)
        assertEquals("remote_adb_password_tap_blocked", result.receipts.single().failureCode)
        assertEquals(0, transport.events.count { it.startsWith("tap:") })
    }

    @Test fun screenshotIsNotExportedWhenPasswordFieldIsVisible() = runBlocking {
        val password = RemoteAdbUiNode(
            index = 0, className = "android.widget.EditText",
            resourceId = "com.android.chrome:id/password",
            left = 0, top = 0, right = 100, bottom = 60,
            editable = true, focused = true, password = true
        )
        val transport = FakeTransport().apply {
            current = snapshot("a", emptySet(), nodes = listOf(password))
        }
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(RemoteAdbStep.Screenshot))
        assertEquals("failed", result.status)
        assertEquals("remote_adb_sensitive_screen_screenshot_blocked", result.receipts.single().failureCode)
        assertEquals(0, transport.events.count { it == "screenshot" })
    }

    @Test fun batchSizeAndMutationPostconditionsAreRequired() = runBlocking {
        val transport = FakeTransport()
        val tooMany = List(13) { RemoteAdbStep.Snapshot }
        assertEquals("remote_adb_batch_size_invalid",
            RemoteAdbBatchExecutor(transport).execute(tooMany).receipts.single().failureCode)
        assertEquals("remote_adb_tap_arguments_invalid",
            RemoteAdbBatchExecutor(transport).execute(listOf(
                RemoteAdbStep.Tap(1, 1, hash("a"), expectedVisibleTextAfter = "")
            )).receipts.single().failureCode)
    }

    @Test fun hierarchyIndexTapResolvesOnlyTheFreshActionableNodeCenter() = runBlocking {
        val target = RemoteAdbUiNode(
            index = 7, className = "android.widget.Button", text = "Continue",
            left = 10, top = 20, right = 110, bottom = 220, clickable = true
        )
        val transport = FakeTransport().apply {
            current = snapshot("a", emptySet(), nodes = listOf(target))
            nextAfterTap = snapshot("b", setOf("Continue"))
        }
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.TapNode(7, hash("a"), "Continue")
        ))
        assertEquals("completed", result.status)
        assertEquals("tap:60,120", transport.events.first { it.startsWith("tap:") })
    }

    @Test fun hierarchyIndexTapRejectsMissingDisabledAndPasswordNodes() = runBlocking {
        val missing = FakeTransport().apply { current = snapshot("a", emptySet()) }
        val missingResult = RemoteAdbBatchExecutor(missing).execute(listOf(
            RemoteAdbStep.TapNode(99, hash("a"), "Continue")
        ))
        assertEquals("remote_adb_tap_node_not_found_or_ambiguous",
            missingResult.receipts.single().failureCode)
        assertEquals(0, missing.events.count { it.startsWith("tap:") })

        val disabled = RemoteAdbUiNode(
            index = 8, className = "android.widget.Button",
            left = 0, top = 0, right = 100, bottom = 100,
            clickable = true, enabled = false
        )
        val disabledTransport = FakeTransport().apply {
            current = snapshot("a", emptySet(), nodes = listOf(disabled))
        }
        val disabledResult = RemoteAdbBatchExecutor(disabledTransport).execute(listOf(
            RemoteAdbStep.TapNode(8, hash("a"), "Continue")
        ))
        assertEquals("remote_adb_tap_target_not_actionable",
            disabledResult.receipts.single().failureCode)
        assertEquals(0, disabledTransport.events.count { it.startsWith("tap:") })

        val password = RemoteAdbUiNode(
            index = 9, className = "android.widget.EditText",
            left = 0, top = 0, right = 100, bottom = 100,
            clickable = true, editable = true, password = true
        )
        val passwordTransport = FakeTransport().apply {
            current = snapshot("a", emptySet(), nodes = listOf(password))
        }
        val passwordResult = RemoteAdbBatchExecutor(passwordTransport).execute(listOf(
            RemoteAdbStep.TapNode(9, hash("a"), "Continue")
        ))
        assertEquals("remote_adb_password_tap_blocked",
            passwordResult.receipts.single().failureCode)
        assertEquals(0, passwordTransport.events.count { it.startsWith("tap:") })
    }

    @Test fun hierarchyIndexTapRequiresFreshTreeHash() = runBlocking {
        val transport = FakeTransport()
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.TapNode(0, hash("b"), "Continue")
        ))
        assertEquals("remote_adb_tree_precondition_stale", result.receipts.single().failureCode)
        assertEquals(0, transport.events.count { it.startsWith("tap:") })
    }





    @Test fun exactLabelTapAndFocusedTextCanRunWithoutPrecomputedFutureTreeHashes() = runBlocking {
        val button = RemoteAdbUiNode(
            index = 4, className = "android.widget.Button", text = "Continue",
            left = 10, top = 10, right = 110, bottom = 60, clickable = true
        )
        val tapTransport = FakeTransport().apply {
            current = snapshot("a", setOf("Continue"), nodes = listOf(button))
            nextAfterTap = snapshot("b", setOf("Form"))
        }
        val tapResult = RemoteAdbBatchExecutor(tapTransport).execute(listOf(
            RemoteAdbStep.TapLabel("Continue", "Form")
        ))
        assertEquals("completed", tapResult.status)
        assertEquals(1, tapTransport.events.count { it.startsWith("tap:") })

        val typeTransport = FakeTransport().apply {
            nextAfterType = snapshot("b", setOf("Typed"), focusedLength = 5)
        }
        val typeResult = RemoteAdbBatchExecutor(typeTransport).execute(listOf(
            RemoteAdbStep.TypeFocused("hello", 5)
        ))
        assertEquals("completed", typeResult.status)
        assertEquals(1, typeTransport.events.count { it == "type:hello" })
    }

    @Test fun scrollTargetsOnlyFreshEnabledScrollableNodes() = runBlocking {
        val scrollable = RemoteAdbUiNode(
            index = 7, className = "android.widget.ScrollView",
            left = 10, top = 20, right = 210, bottom = 420, scrollable = true
        )
        val transport = FakeTransport().apply {
            current = snapshot("a", emptySet(), nodes = listOf(scrollable))
        }
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.Scroll(7, "down", 350, hash("a"), "Scrolled")
        ))
        assertEquals("completed", result.status)
        assertEquals(1, transport.events.count { it == "swipe" })
    }

    @Test fun scrollRejectsNonScrollableAndUnknownTargetsWithoutGesture() = runBlocking {
        val transport = FakeTransport()
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.Scroll(0, "down", 350, hash("a"), "Scrolled")
        ))
        assertEquals("failed", result.status)
        assertEquals("remote_adb_scroll_target_not_scrollable", result.receipts.single().failureCode)
        assertEquals(0, transport.events.count { it == "swipe" })
    }

    @Test fun unauthorizedAiStudioOriginCannotBeObservedOrControlled() = runBlocking {
        val transport = FakeTransport().apply {
            current = current.copy(browserHost = "aistudio.google.com")
        }
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(RemoteAdbStep.Snapshot))
        assertEquals("failed", result.status)
        assertEquals("remote_adb_site_automation_not_authorized", result.receipts.single().failureCode)
    }

    @Test fun arbitraryHttpsWebsiteCanBeOpenedWhenChromeIsOwnerApproved() = runBlocking {
        val transport = FakeTransport()
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.OpenUrl("https://example.org/workflow", "Ready")
        ))
        assertEquals("completed", result.status)
        assertEquals("open:https://example.org/workflow", transport.events.first())
    }

    @Test fun nonChromeAppRequiresExplicitOwnerScopeBeforeAnyAction() = runBlocking {
        val transport = FakeTransport().apply {
            current = current.copy(packageName = "com.example.notes")
        }
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.Tap(20, 30, hash("a"), "Prompt")
        ))
        assertEquals("failed", result.status)
        assertEquals("remote_adb_app_not_owner_approved", result.receipts.single().failureCode)
        assertEquals(0, transport.events.count { it.startsWith("tap:") })
    }

    @Test fun ownerApprovedNonChromeAppCanReceiveBoundedActions() = runBlocking {
        val transport = FakeTransport().apply {
            current = current.copy(packageName = "com.example.notes")
            nextAfterTap = snapshot("b", setOf("Saved")).copy(packageName = "com.example.notes")
        }
        val result = RemoteAdbBatchExecutor(
            transport,
            approvedPackages = setOf("com.android.chrome", "com.example.notes")
        ).execute(listOf(RemoteAdbStep.Tap(20, 30, hash("a"), "Saved")))
        assertEquals("completed", result.status)
        assertEquals(1, transport.events.count { it.startsWith("tap:") })
    }

    @Test fun cancellationInterruptsAnActiveGestureBeforeItCanReportSuccess() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val transport = FakeTransport().apply {
            swipeStarted = started
            swipeGate = gate
        }
        val job = launch {
            RemoteAdbBatchExecutor(transport).execute(listOf(RemoteAdbStep.SwipeAuto("left")))
        }
        started.await()
        job.cancel()
        job.join()
        assertTrue(job.isCancelled)
        assertFalse(transport.events.contains("back"))
    }

    @Test fun appLaunchRequiresOwnerApprovalAndVerifiesTheForegroundPackage() = runBlocking {
        val transport = FakeTransport()
        val denied = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.LaunchApp("com.example.notes")
        ))
        assertEquals("failed", denied.status)
        assertEquals("remote_adb_app_not_owner_approved", denied.receipts.single().failureCode)
        assertEquals(0, transport.events.count { it.startsWith("launch:") })

        val approvedTransport = FakeTransport()
        val approved = RemoteAdbBatchExecutor(
            approvedTransport,
            approvedPackages = setOf("com.android.chrome", "com.example.notes")
        ).execute(listOf(
            RemoteAdbStep.LaunchApp("com.example.notes"),
            RemoteAdbStep.Snapshot
        ))
        assertEquals("completed", approved.status)
        assertEquals("com.example.notes", approved.receipts.first().packageName)
        assertEquals("launch:com.example.notes", approvedTransport.events.first())
    }

    @Test fun voiceFriendlyTapLabelVerifiesFreshTreeChangeWithoutGuessingTheNextScreen() = runBlocking {
        val target = RemoteAdbUiNode(
            index = 4, className = "android.widget.Button", text = "Continue",
            left = 10, top = 20, right = 110, bottom = 120, clickable = true
        )
        val transport = FakeTransport().apply {
            current = snapshot("a", setOf("Continue"), nodes = listOf(target))
            nextAfterTap = snapshot("b", setOf("Next screen"))
        }
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.TapLabel("Continue")
        ))
        assertEquals("completed", result.status)
        assertEquals("tap_label", result.receipts.single().action)
        assertEquals("b".padEnd(64, '0'), result.receipts.single().treeSha256)
    }

    @Test fun voiceFriendlyTypeFocusedComputesItsOwnLengthPostconditionButStillBlocksPasswords() = runBlocking {
        val transport = FakeTransport().apply {
            current = snapshot("a", emptySet(), focusedLength = 0)
            nextAfterType = snapshot("b", setOf("Typed"), focusedLength = 5)
        }
        val result = RemoteAdbBatchExecutor(transport).execute(listOf(
            RemoteAdbStep.TypeFocused("hello")
        ))
        assertEquals("completed", result.status)
        assertEquals("type_focused", result.receipts.single().action)

        val password = RemoteAdbUiNode(
            index = 0, className = "android.widget.EditText", resourceId = "com.example:id/password",
            left = 0, top = 0, right = 100, bottom = 60,
            editable = true, focused = true, password = true
        )
        val blocked = FakeTransport().apply {
            current = snapshot("a", emptySet(), focusedLength = 0, nodes = listOf(password))
        }
        val blockedResult = RemoteAdbBatchExecutor(blocked).execute(listOf(
            RemoteAdbStep.TypeFocused("secret")
        ))
        assertEquals("remote_adb_password_input_blocked", blockedResult.receipts.single().failureCode)
        assertEquals(0, blocked.events.count { it.startsWith("type:") })
    }

    @Test fun voiceFriendlyScrollSwipeAndBackVerifyThatTheScreenTreeChanged() = runBlocking {
        val scrollable = RemoteAdbUiNode(
            index = 7, className = "android.widget.ScrollView",
            left = 10, top = 20, right = 210, bottom = 420, scrollable = true
        )
        val scrollTransport = FakeTransport().apply {
            current = snapshot("a", emptySet(), nodes = listOf(scrollable))
        }
        val scroll = RemoteAdbBatchExecutor(scrollTransport).execute(listOf(
            RemoteAdbStep.ScrollAuto("down")
        ))
        assertEquals("completed", scroll.status)
        assertEquals("swipe", scrollTransport.events.first { it == "swipe" })

        val swipeTransport = FakeTransport()
        val swipe = RemoteAdbBatchExecutor(swipeTransport).execute(listOf(
            RemoteAdbStep.SwipeAuto("left")
        ))
        assertEquals("completed", swipe.status)
        assertEquals("swipe", swipeTransport.events.first { it == "swipe" })

        val backTransport = FakeTransport()
        val back = RemoteAdbBatchExecutor(backTransport).execute(listOf(RemoteAdbStep.Back()))
        assertEquals("completed", back.status)
        assertEquals("back", backTransport.events.first { it == "back" })
    }

    @Test fun nonHttpsNavigationIsRejected() = runBlocking {
        val result = RemoteAdbBatchExecutor(FakeTransport()).execute(listOf(
            RemoteAdbStep.OpenUrl("http://example.org", "Ready")
        ))
        assertEquals("remote_adb_url_not_approved", result.receipts.single().failureCode)
    }

    private companion object {
        fun hash(value: String): String = java.security.MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
        fun termuxSnapshot(value: String, text: Set<String>) = RemoteAdbUiSnapshot(
            packageName = RemoteAdbAppScopePolicy.TERMUX_PACKAGE,
            treeSha256 = hash(value),
            visibleText = text,
            nodes = listOf(RemoteAdbUiNode(
                index = 0, className = "com.termux.view.TerminalView",
                left = 0, top = 0, right = 500, bottom = 900, focused = true
            )),
            screenWidth = 500,
            screenHeight = 900
        )

        fun snapshot(
            value: String,
            text: Set<String>,
            focusedLength: Int? = null,
            nodes: List<RemoteAdbUiNode> = emptyList(),
            browserHost: String = "example.org",
            packageName: String = "com.android.chrome"
        ) = RemoteAdbUiSnapshot(
            packageName = packageName,
            treeSha256 = hash(value),
            visibleText = text,
            focusedEditableTextLength = focusedLength,
            nodes = if (nodes.isNotEmpty()) nodes else listOf(
                RemoteAdbUiNode(
                    index = 0, className = "android.widget.Button",
                    left = 0, top = 0, right = 100, bottom = 100, clickable = true
                ),
                RemoteAdbUiNode(
                    index = 1, className = "android.widget.EditText",
                    resourceId = "com.android.chrome:id/prompt",
                    left = 0, top = 0, right = 100, bottom = 100,
                    editable = true, focused = true
                )
            ),
            browserHost = browserHost,
            screenWidth = 500,
            screenHeight = 900
        )
    }
}
