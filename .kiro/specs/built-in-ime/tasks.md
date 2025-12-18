# Implementation Plan - Built-in Input Method Editor (IME)

- [x] 1. Create AutoGLMInputMethodService



  - Create new package `com.autoglm.phone.ime`
  - Implement `AutoGLMInputMethodService` extending `InputMethodService`
  - Override `onCreateInputView()` to return null (invisible keyboard)
  - Implement `commitTextToApp()` method for text input
  - Implement `validateInputConnection()` method
  - Add static instance management for direct communication
  - _Requirements: 1.1, 1.5, 2.1, 2.2, 2.3_

- [ ]* 1.1 Write property test for text commitment
  - **Property 2: Text Commitment Success**
  - **Validates: Requirements 2.1, 2.2**

- [x] 2. Implement IME broadcast communication

  - Create broadcast receiver in `AutoGLMInputMethodService`
  - Define action constant `ACTION_INPUT_TEXT`
  - Register receiver in `onCreate()`
  - Unregister receiver in `onDestroy()`
  - Handle text input broadcasts
  - _Requirements: 4.1, 4.2, 4.3_

- [ ]* 2.1 Write property test for input connection validation
  - **Property 7: Input Connection Validation Before Commit**
  - **Validates: Requirements 4.2**



- [x] 3. Create IME configuration files

  - Create `res/xml/input_method.xml` configuration file
  - Set `settingsActivity` to MainActivity
  - Set `supportsSwitchingToNextInputMethod` to true


  - _Requirements: 1.1, 1.2_


- [ ] 4. Register IME service in AndroidManifest.xml
  - Add `<service>` declaration for `AutoGLMInputMethodService`
  - Set `android:permission="android.permission.BIND_INPUT_METHOD"`
  - Add `<intent-filter>` with `android.view.InputMethod` action

  - Add `<meta-data>` pointing to `input_method.xml`
  - Set `android:exported="true"`
  - _Requirements: 1.1, 1.2, 1.3_

- [x] 5. Add WRITE_SECURE_SETTINGS permission


  - Add permission to AndroidManifest.xml
  - Add `tools:ignore="ProtectedPermissions"` attribute
  - Document ADB grant command in setup guide
  - _Requirements: 3.1, 3.2, 3.4_


- [ ] 6. Enhance InputManager with IME switching
  - Add `switchToBuiltInIME()` method
  - Add `restoreOriginalIME()` method
  - Add `savedIME` field to store original IME
  - Implement IME switching using `Settings.Secure`

  - Add error handling for permission denied
  - _Requirements: 3.1, 3.2, 3.4, 3.5_

- [ ]* 6.1 Write property test for IME switching round trip
  - **Property 6: Task Completion Restores Original IME**
  - **Validates: Requirements 3.4**



- [ ] 7. Implement built-in IME detection
  - Add `isBuiltInIMEEnabled()` method to InputManager
  - Query `Settings.Secure.ENABLED_INPUT_METHODS`
  - Check if built-in IME ID is in enabled list

  - Add logging for detection results
  - _Requirements: 1.3, 1.4, 6.1_

- [ ] 8. Implement inputText() with built-in IME
  - Add `inputViaBuiltInIME()` method to InputManager
  - Get IME service instance

  - Validate input connection
  - Call `commitTextToApp()` on IME service
  - Add error handling and logging
  - _Requirements: 2.1, 2.2, 2.4, 2.5_

- [x]* 8.1 Write property test for text input success



  - **Property 3: Text Input Return Status Matches Result**
  - **Validates: Requirements 2.5**

- [ ] 9. Implement ADB Keyboard fallback
  - Keep existing `inputViaADBKeyboard()` method

  - Modify `inputText()` to try built-in IME first
  - Fallback to ADB Keyboard if built-in IME unavailable
  - Add logging for fallback usage
  - _Requirements: 7.1, 7.2, 7.4_

- [ ] 10. Update MainActivity task lifecycle
  - Modify `startTask()` to check built-in IME status
  - Add IME switching before task execution
  - Add IME restoration in finally block


  - Update `stopTask()` to restore IME
  - Add logging for IME operations
  - _Requirements: 3.1, 3.2, 3.3, 3.4, 5.1, 5.4_

- [x]* 10.1 Write property test for task start IME switch


  - **Property 4: Task Start Triggers IME Switch**
  - **Validates: Requirements 3.2**


- [ ]* 10.2 Write property test for Type actions using built-in IME
  - **Property 5: Type Actions Use Built-in IME**
  - **Validates: Requirements 3.3**



- [x] 11. Create built-in IME not enabled dialog

  - Create `showBuiltInIMENotEnabledDialog()` method
  - Add dialog with setup instructions (4 steps)

  - Add button to open system input method settings
  - Add cancel button
  - _Requirements: 6.2, 6.3, 6.4_


- [ ] 12. Update environment check for built-in IME
  - Add `checkBuiltInIME()` method to MainActivity
  - Add status indicator for built-in IME
  - Add click listener to show help dialog
  - Update `runEnvironmentChecks()` to include IME check
  - _Requirements: 6.1, 6.2, 6.5_



- [ ] 13. Update fragment_config.xml layout
  - Add LinearLayout for built-in IME status
  - Add TextView for "内置输入法" label
  - Add Button for status indicator
  - Style consistently with other status indicators
  - _Requirements: 6.1, 6.5_

- [ ] 14. Implement error handling and logging
  - Add detailed logging for IME operations
  - Log error codes and stack traces on failures
  - Log IME state transitions
  - Log input connection status
  - Add diagnostic information for troubleshooting
  - _Requirements: 8.1, 8.2, 8.3, 8.4, 8.5_


- [ ]* 14.1 Write property test for error logging
  - **Property 11: Error Logging on IME Operation Failure**
  - **Validates: Requirements 8.1**

- [ ] 15. Implement security measures
  - Add source validation for input requests
  - Add task execution state tracking
  - Reject input when not executing task
  - Log security warnings for unauthorized access
  - Ensure no external communication
  - _Requirements: 9.1, 9.2, 9.3, 9.4_

- [ ]* 15.1 Write property test for source validation
  - **Property 13: Source Validation for Input Requests**

  - **Validates: Requirements 9.1**

- [ ]* 15.2 Write property test for no interception when idle
  - **Property 14: No Interception When Idle**
  - **Validates: Requirements 9.3**

- [ ] 16. Add performance monitoring
  - Add timing measurements for text input operations
  - Add timing measurements for IME switching
  - Log performance metrics
  - Add timeout handling (500ms for input, 1s for switch)
  - _Requirements: 10.1, 10.3, 10.4_

- [ ]* 16.1 Write property test for text input performance
  - **Property 16: Text Input Performance**
  - **Validates: Requirements 10.1**

- [-]* 16.2 Write property test for IME switch performance

  - **Property 18: IME Switch Performance**
  - **Validates: Requirements 10.4**

- [ ] 17. Implement retry logic for text input
  - Add retry counter to `inputText()` method
  - Implement exponential backoff for retries
  - Set maximum retry count to 2
  - Log retry attempts
  - _Requirements: 10.5_

- [ ]* 17.1 Write property test for sequential input independence
  - **Property 17: Sequential Input Independence**
  - **Validates: Requirements 10.2**

- [x] 18. Update documentation


  - Update ADB_KEYBOARD_SETUP.md to mention built-in IME
  - Create BUILT_IN_IME_SETUP.md with setup instructions
  - Document WRITE_SECURE_SETTINGS permission requirement

  - Add ADB grant command to documentation
  - Update TROUBLESHOOTING.md with IME-related issues
  - _Requirements: 6.3, 7.3_

- [x] 19. Update UPDATE_LOG.md

  - Add v1.7.0 section
  - Document built-in IME implementation
  - Document automatic IME switching


  - Document backward compatibility with ADB Keyboard
  - Document permission requirements

  - _Requirements: All_

- [ ] 20. Update strings.xml
  - Add string for built-in IME status label
  - Add string for built-in IME help dialog title
  - Add string for built-in IME help dialog message


  - Add string for setup instructions
  - _Requirements: 6.2, 6.3, 6.4_

- [ ] 21. Checkpoint - Ensure all tests pass
  - Ensure all tests pass, ask the user if questions arise.

- [ ] 22. Build and test on device
  - Build APK with built-in IME
  - Install on test device
  - Grant WRITE_SECURE_SETTINGS permission via ADB
  - Enable built-in IME in system settings
  - Test task execution with automatic IME switching
  - Test text input in various apps (WeChat, Taobao, etc.)
  - Test IME restoration after task completion
  - Test fallback to ADB Keyboard
  - _Requirements: All_

- [ ] 23. Final Checkpoint - Ensure all tests pass
  - Ensure all tests pass, ask the user if questions arise.
