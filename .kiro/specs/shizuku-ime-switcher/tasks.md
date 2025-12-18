# Implementation Plan - Shizuku IME Auto-Switcher

- [x] 1. Add Shizuku dependencies and permissions


  - Add Shizuku API dependency to `app/build.gradle.kts`
  - Add Shizuku Provider dependency to `app/build.gradle.kts`
  - Add Shizuku permission to `AndroidManifest.xml`
  - Sync Gradle and verify dependencies
  - _Requirements: 1.1_

- [x] 2. Create ShizukuInputManager class


  - Create new file `ShizukuInputManager.kt` in `device` package
  - Implement constructor with Context parameter
  - Add companion object with constants (TAG, ADB_KEYBOARD_ID)
  - Add private field `originalIme: String?` for storing original IME
  - _Requirements: 2.1, 2.3_

- [x] 3. Implement Shizuku status check methods



  - Implement `isShizukuAvailable()` using `Shizuku.pingBinder()`
  - Implement `hasShizukuPermission()` using `Shizuku.checkSelfPermission()`
  - Implement `requestShizukuPermission()` using `Shizuku.requestPermission()`
  - Add proper exception handling for each method
  - Add logging for status checks
  - _Requirements: 1.1, 1.3, 1.4_

- [x] 4. Implement getCurrentIme() method


  - Create suspend function `getCurrentIme(): String?`
  - Use `Shizuku.newProcess()` to execute `settings get secure default_input_method`
  - Read process output using BufferedReader
  - Wait for process completion with timeout (500ms)
  - Return trimmed IME ID or null on failure
  - Add error logging
  - _Requirements: 2.2, 2.3, 9.2_

- [x] 5. Implement switchToAdbKeyboard() method


  - Create suspend function `switchToAdbKeyboard(): Boolean`
  - Call `getCurrentIme()` and save to `originalIme`
  - Use `Shizuku.newProcess()` to execute `ime set com.android.adbkeyboard/.AdbIME`
  - Wait for process completion with timeout (1s)
  - Check exit code (0 = success)
  - Add 500ms delay after successful switch
  - Add error logging
  - _Requirements: 3.1, 3.2, 3.3, 3.5, 9.1_

- [x] 6. Implement restoreOriginalIme() method


  - Create suspend function `restoreOriginalIme(): Boolean`
  - Check if `originalIme` is not null
  - Use `Shizuku.newProcess()` to execute `ime set <originalIme>`
  - Wait for process completion with timeout (1s)
  - Check exit code (0 = success)
  - Clear `originalIme` after restoration
  - Add error logging
  - _Requirements: 4.1, 4.2, 4.3, 4.4, 9.3, 10.4_

- [x] 7. Implement inputText() method with auto-switching


  - Create suspend function `inputText(text: String): Boolean`
  - Call `switchToAdbKeyboard()` and check result
  - If switch fails, return false
  - Send clear text broadcast (`ADB_CLEAR_TEXT`)
  - Wait 500ms
  - Send input text broadcast (`ADB_INPUT_B64` with Base64 encoded text)
  - Wait 1000ms
  - Call `restoreOriginalIme()`
  - Return true if all steps succeed
  - Add comprehensive error handling with try-catch-finally
  - _Requirements: 3.1, 3.3, 4.1, 4.2_

- [x] 8. Implement Shizuku lifecycle listeners



  - Create `OnRequestPermissionResultListener` for permission results
  - Create `OnBinderDeadListener` for Shizuku service death
  - Implement `registerListeners()` method to add listeners
  - Implement `unregisterListeners()` method to remove listeners
  - Add logging for listener events
  - _Requirements: 1.5, 8.2_

- [x] 9. Update MainActivity - Add Shizuku status check
  - Add `lateinit var statusShizuku: Button` field
  - Initialize `statusShizuku` in `initConfigViews()`
  - Add `checkShizukuStatus()` method to check Shizuku status
  - Call `checkShizukuStatus()` in `runEnvironmentChecks()`
  - Update status button text and color based on Shizuku state
  - Add click listener to `layoutStatusShizuku` for user interaction
  - _Requirements: 5.1, 5.2, 5.3, 5.4, 5.5_

- [x] 10. Update MainActivity - Add Shizuku help dialog
  - Implement `showShizukuHelpDialog()` method
  - Create dialog with setup instructions
  - Show download links and activation steps
  - Add "了解更多" button linking to https://shizuku.rikka.app/
  - Add click listener to handle different Shizuku states
  - Request permission when needed
  - _Requirements: 6.1, 6.2, 6.3, 6.4, 6.5_

- [x] 11. Update MainActivity - Register Shizuku listeners
  - ShizukuInputManager listeners are registered in AutoGLMService
  - MainActivity accesses ShizukuInputManager via service instance
  - Permission results handled by ShizukuInputManager internally
  - Binder death handled by ShizukuInputManager internally
  - _Requirements: 1.5, 8.2_

- [x] 12. Update fragment_config.xml layout
  - Add LinearLayout for Shizuku status (id: layout_status_shizuku)
  - Add TextView with text "Shizuku (可选): "
  - Add Button for status indicator (id: statusShizuku)
  - Style consistently with other status indicators
  - Position after accessibility service check
  - _Requirements: 5.1, 5.5_

- [x] 13. Update InputManager - Integrate ShizukuInputManager
  - Add `var shizukuInputManager: ShizukuInputManager?` field
  - Update `inputText()` method to check Shizuku availability
  - If Shizuku available and has permission, use `shizukuInputManager.inputText()`
  - Otherwise, use existing broadcast-based method
  - Add logging for which method is used
  - _Requirements: 7.1, 7.2, 7.4_

- [x] 14. Update AutoGLMService - Pass ShizukuInputManager
  - Create ShizukuInputManager instance in `onServiceConnected()`
  - Pass ShizukuInputManager to InputManager via property assignment
  - Register Shizuku listeners in `onServiceConnected()`
  - Unregister Shizuku listeners in `onDestroy()`
  - Ensure proper initialization order
  - _Requirements: 1.1_

- [x] 15. Update strings.xml



  - Add string for Shizuku status label: "Shizuku状态"
  - Add string for Shizuku help dialog title: "关于Shizuku"
  - Add string for not installed message
  - Add string for not running message
  - Add string for permission denied message
  - Add string for setup instructions
  - _Requirements: 6.2, 6.3, 6.4_

- [ ] 16. Add error handling and logging
  - Add try-catch blocks for all Shizuku operations
  - Log errors with stack traces
  - Log successful operations with details
  - Add timeout handling for shell commands
  - Log performance metrics (execution time)
  - _Requirements: 8.1, 8.2, 8.3, 8.4, 8.5_

- [ ] 17. Implement command validation
  - Create `validateCommand(command: Array<String>)` method
  - Check command is one of allowed commands (settings get, ime set)
  - Validate IME ID format
  - Log validation failures
  - _Requirements: 10.1, 10.2_

- [ ] 18. Add performance monitoring
  - Add timing measurement for `getCurrentIme()`
  - Add timing measurement for `switchToAdbKeyboard()`
  - Add timing measurement for `restoreOriginalIme()`
  - Log performance metrics
  - Add warnings if operations exceed expected time
  - _Requirements: 9.1, 9.2, 9.3, 9.4_

- [x] 19. Update documentation


  - Create `SHIZUKU_SETUP.md` with detailed setup instructions
  - Update `QUICK_START.md` to mention Shizuku option
  - Update `TROUBLESHOOTING.md` with Shizuku-related issues
  - Add Shizuku section to `README.md`
  - Document fallback behavior
  - _Requirements: 6.5_




- [ ] 20. Update UPDATE_LOG.md
  - Add new version section (v1.8.0 or appropriate)
  - Document Shizuku integration
  - Document automatic IME switching feature
  - Document fallback behavior
  - List new dependencies
  - _Requirements: All_

- [x] 21. Checkpoint - Build and verify



  - Build APK successfully
  - Verify no compilation errors
  - Verify Shizuku dependencies are included
  - Verify permissions are declared
  - Ask user if questions arise

- [ ] 22. Manual testing - Shizuku setup
  - Install Shizuku app on test device
  - Enable wireless debugging
  - Activate Shizuku service
  - Grant Shizuku permission to AutoGLM Phone
  - Verify status shows "✅ 已就绪"
  - _Requirements: 1.1, 1.3, 1.4, 5.5_

- [ ] 23. Manual testing - IME switching
  - Set a non-ADB Keyboard as default IME (e.g., Gboard)
  - Execute a task with Type action
  - Verify IME automatically switches to ADB Keyboard
  - Verify text input works
  - Verify IME restores to original after task completion
  - Check logs for successful operations
  - _Requirements: 2.1, 2.2, 3.1, 3.2, 3.3, 4.1, 4.3_

- [ ] 24. Manual testing - Fallback behavior
  - Disable Shizuku or revoke permission
  - Verify status shows appropriate warning
  - Execute a task with Type action
  - Verify fallback to clipboard method
  - Verify task still completes successfully
  - _Requirements: 7.1, 7.2, 7.4_

- [ ] 25. Manual testing - Error scenarios
  - Test with Shizuku not installed
  - Test with Shizuku not running
  - Test with permission denied
  - Test with Shizuku service killed during task
  - Verify appropriate error messages and UI updates
  - _Requirements: 8.1, 8.2, 8.3, 8.4_

- [ ] 26. Manual testing - Performance
  - Measure time for IME switch (should be < 1s)
  - Measure time for IME query (should be < 500ms)
  - Measure time for IME restore (should be < 1s)
  - Verify no noticeable delay in task execution
  - _Requirements: 9.1, 9.2, 9.3, 9.4_

- [ ] 27. Final checkpoint - Ensure all tests pass
  - Ensure all tests pass, ask the user if questions arise.

