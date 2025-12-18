# Requirements Document - Shizuku IME Auto-Switcher

## Introduction

This feature implements automatic input method switching using Shizuku API, eliminating the need for users to manually switch to ADB Keyboard before executing tasks. The system will automatically switch to ADB Keyboard when text input is needed, then restore the original input method after completion.

## Glossary

- **Shizuku**: A third-party Android app that provides shell command execution capabilities without root access
- **IME (Input Method Editor)**: Android input method/keyboard
- **ADB Keyboard**: A special keyboard app that accepts text input via broadcast intents
- **Shell Command**: System-level commands executed with elevated privileges
- **Original IME**: The user's default input method before task execution

## Requirements

### Requirement 1: Shizuku Integration

**User Story:** As a developer, I want to integrate Shizuku API into the app, so that the app can execute shell commands to switch input methods.

#### Acceptance Criteria

1. WHEN the app starts THEN the system SHALL check if Shizuku is installed and running
2. WHEN Shizuku is not available THEN the system SHALL display a help dialog with installation instructions
3. WHEN Shizuku permission is not granted THEN the system SHALL request permission from the user
4. WHEN Shizuku permission is granted THEN the system SHALL enable automatic IME switching features
5. WHEN Shizuku service dies THEN the system SHALL detect the event and notify the user

### Requirement 2: IME State Management

**User Story:** As a user, I want the app to remember my original input method, so that it can be restored after task completion.

#### Acceptance Criteria

1. WHEN a task starts THEN the system SHALL query and save the current input method ID
2. WHEN querying current IME THEN the system SHALL use shell command `settings get secure default_input_method`
3. WHEN the query succeeds THEN the system SHALL store the IME ID in memory
4. WHEN the query fails THEN the system SHALL log the error and use fallback behavior
5. WHEN the saved IME ID is null THEN the system SHALL not attempt to restore IME

### Requirement 3: Automatic IME Switching

**User Story:** As a user, I want the app to automatically switch to ADB Keyboard when needed, so that I don't have to manually change input methods.

#### Acceptance Criteria

1. WHEN a Type action is about to execute THEN the system SHALL switch to ADB Keyboard
2. WHEN switching IME THEN the system SHALL use shell command `ime set com.android.adbkeyboard/.AdbIME`
3. WHEN the switch succeeds THEN the system SHALL proceed with text input
4. WHEN the switch fails THEN the system SHALL log the error and show user notification
5. WHEN switching IME THEN the system SHALL wait 500ms for the switch to complete

### Requirement 4: IME Restoration

**User Story:** As a user, I want my original input method restored after task completion, so that I can continue using my preferred keyboard.

#### Acceptance Criteria

1. WHEN a task completes successfully THEN the system SHALL restore the original IME
2. WHEN a task fails or is stopped THEN the system SHALL restore the original IME
3. WHEN restoring IME THEN the system SHALL use shell command `ime set <original_ime_id>`
4. WHEN restoration succeeds THEN the system SHALL log the success
5. WHEN restoration fails THEN the system SHALL log the error but not block task completion

### Requirement 5: User Interface Updates

**User Story:** As a user, I want to see Shizuku status in the environment check section, so that I know if automatic IME switching is available.

#### Acceptance Criteria

1. WHEN viewing the config page THEN the system SHALL display Shizuku status indicator
2. WHEN Shizuku is not installed THEN the status SHALL show "❌ 未安装"
3. WHEN Shizuku is installed but not running THEN the status SHALL show "⚠️ 未启动"
4. WHEN Shizuku is running but permission not granted THEN the status SHALL show "⚠️ 未授权"
5. WHEN Shizuku is ready THEN the status SHALL show "✅ 已就绪"

### Requirement 6: Help and Guidance

**User Story:** As a user, I want clear instructions on how to set up Shizuku, so that I can enable automatic IME switching.

#### Acceptance Criteria

1. WHEN clicking on Shizuku status indicator THEN the system SHALL show a help dialog
2. WHEN Shizuku is not installed THEN the dialog SHALL provide download links and installation steps
3. WHEN Shizuku is not running THEN the dialog SHALL provide activation instructions
4. WHEN permission is not granted THEN the dialog SHALL explain how to grant permission
5. WHEN the help dialog is shown THEN it SHALL include links to official Shizuku documentation

### Requirement 7: Fallback Behavior

**User Story:** As a user, I want the app to work even without Shizuku, so that I can still use manual IME switching if needed.

#### Acceptance Criteria

1. WHEN Shizuku is not available THEN the system SHALL use the existing manual IME switching approach
2. WHEN using fallback mode THEN the system SHALL check if ADB Keyboard is currently enabled
3. WHEN ADB Keyboard is not enabled in fallback mode THEN the system SHALL show a warning to the user
4. WHEN text input is needed in fallback mode THEN the system SHALL proceed with current IME
5. WHEN fallback mode is active THEN the system SHALL log this information

### Requirement 8: Error Handling

**User Story:** As a developer, I want comprehensive error handling for Shizuku operations, so that failures are properly logged and handled.

#### Acceptance Criteria

1. WHEN a Shizuku operation fails THEN the system SHALL log the error with stack trace
2. WHEN Shizuku binder dies THEN the system SHALL log the event and update UI status
3. WHEN shell command execution times out THEN the system SHALL log timeout and return failure
4. WHEN permission is denied THEN the system SHALL log the denial and show user guidance
5. WHEN an unexpected exception occurs THEN the system SHALL catch it and log details

### Requirement 9: Performance Requirements

**User Story:** As a user, I want IME switching to be fast, so that task execution is not significantly delayed.

#### Acceptance Criteria

1. WHEN switching IME THEN the operation SHALL complete within 1 second
2. WHEN querying current IME THEN the operation SHALL complete within 500ms
3. WHEN restoring IME THEN the operation SHALL complete within 1 second
4. WHEN shell command execution exceeds timeout THEN the system SHALL abort and return failure
5. WHEN multiple IME operations are needed THEN they SHALL execute sequentially with proper delays

### Requirement 10: Security and Privacy

**User Story:** As a user, I want to ensure that Shizuku integration does not compromise security, so that my device remains secure.

#### Acceptance Criteria

1. WHEN using Shizuku THEN the system SHALL only execute necessary IME-related commands
2. WHEN executing shell commands THEN the system SHALL validate command parameters
3. WHEN storing IME IDs THEN the system SHALL only store them in memory during task execution
4. WHEN task completes THEN the system SHALL clear stored IME state
5. WHEN Shizuku permission is revoked THEN the system SHALL detect this and update status

