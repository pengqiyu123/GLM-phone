# Implementation Plan

- [x] 1. Implement FloatingWindowManager core functionality


  - Create FloatingWindowManager class with WindowManager integration
  - Implement show() and hide() methods for window lifecycle
  - Set up window layout parameters with TYPE_APPLICATION_OVERLAY
  - Configure 50% transparency (alpha = 0.5)
  - _Requirements: 13.3, 13.4_



- [x] 1.1 Create floating window layout


  - Design XML layout for floating window with semi-transparent background
  - Add TextView for log display with scrolling support
  - Add close button with icon
  - Add expand/collapse indicator

  - _Requirements: 13.4, 13.7, 13.9_

- [x] 1.2 Implement drag functionality


  - Add OnTouchListener to handle drag gestures
  - Track MotionEvent.ACTION_DOWN, ACTION_MOVE, ACTION_UP
  - Update WindowManager.LayoutParams position on drag
  - Prevent drag from moving window off-screen
  - _Requirements: 13.6_

- [x] 1.3 Implement expand/collapse feature


  - Add tap detection for expand/collapse toggle
  - Create collapsed state (small window showing last log line)
  - Create expanded state (larger window showing full log history)
  - Animate transition between states
  - _Requirements: 13.7_

- [ ]* 1.4 Write property test for floating window transparency
  - **Property 22: Floating window transparency**
  - **Validates: Requirements 13.4**

- [x] 2. Implement overlay permission management


  - Add permission check in MainActivity onCreate
  - Implement hasOverlayPermission() using Settings.canDrawOverlays()
  - Create requestOverlayPermission() to launch Settings.ACTION_MANAGE_OVERLAY_PERMISSION
  - Display permission prompt dialog with explanation
  - Handle permission result in onActivityResult
  - _Requirements: 13.1, 13.2_

- [ ]* 2.1 Write property test for permission check on startup
  - **Property 25: Overlay permission check on startup**
  - **Validates: Requirements 13.1, 13.2**

- [x] 3. Integrate FloatingWindowManager with PhoneAgent


  - Add FloatingWindowManager instance to PhoneAgent
  - Modify PhoneAgent to broadcast log messages
  - Call floatingWindow.show() when task starts (if permission granted)
  - Call floatingWindow.updateLog() for each agent step
  - Call floatingWindow.hide() when task completes or stops
  - _Requirements: 13.3, 13.4, 13.8_

- [x] 3.1 Implement log broadcasting mechanism

  - Create LogBroadcaster interface or callback
  - Add log listener registration in PhoneAgent
  - Emit log events for: thinking, action execution, step completion, errors
  - Format log messages with timestamps
  - _Requirements: 13.4_

- [ ]* 3.2 Write property test for floating window visibility
  - **Property 21: Floating window visibility on task start**
  - **Validates: Requirements 13.3, 13.5**

- [ ]* 3.3 Write property test for log updates
  - **Property 23: Floating window log updates**
  - **Validates: Requirements 13.4**

- [ ]* 3.4 Write property test for auto-dismiss
  - **Property 24: Floating window auto-dismiss**
  - **Validates: Requirements 13.8**

- [x] 4. Update MainActivity UI for permission flow

  - Add permission status indicator in UI
  - Show "Grant Overlay Permission" button if not granted
  - Update button to launch permission settings
  - Refresh permission status when returning from settings
  - Display warning if starting task without permission
  - _Requirements: 13.2_

- [x] 5. Add SYSTEM_ALERT_WINDOW permission to manifest

  - Add permission declaration to AndroidManifest.xml
  - Update app documentation about permission requirement
  - _Requirements: 13.1_

- [x] 6. Handle floating window lifecycle edge cases


  - Properly remove window on app termination
  - Handle configuration changes (screen rotation)
  - Prevent memory leaks by cleaning up references
  - Handle WindowManager.BadTokenException gracefully
  - _Requirements: 13.8_

- [ ]* 6.1 Write unit tests for edge cases
  - Test window removal on app termination
  - Test configuration change handling
  - Test permission denial scenarios
  - Test WindowManager exceptions
  - _Requirements: 13.8_

- [ ] 7. Checkpoint - Ensure all tests pass
  - Ensure all tests pass, ask the user if questions arise.

