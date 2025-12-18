# Requirements Document - Built-in Input Method Editor (IME)

## Introduction

This feature implements a built-in Input Method Editor (IME) service within the AutoGLM application to replace the external ADB Keyboard dependency. The built-in IME will allow the application to programmatically input text into other applications without requiring users to install external APKs or manually switch input methods during task execution.

## Glossary

- **IME (Input Method Editor)**: An Android system service that allows applications to provide keyboard input functionality
- **InputMethodService**: Android framework class that provides the base implementation for an IME
- **AutoGLM App**: The main AutoGLM application that uses the IME for automated text input
- **Target App**: Any third-party application (WeChat, Taobao, etc.) where text needs to be input
- **System Input Method**: The default keyboard selected by the user for manual text input
- **Built-in IME**: The custom IME service packaged within the AutoGLM application (AutoGLMInputMethodService)
- **InputConnection**: Android API that represents the connection between an IME and an input field

## Requirements

### Requirement 1: Built-in IME Service Implementation

**User Story:** As a user, I want the AutoGLM app to include its own input method, so that I don't need to install external APKs like ADB Keyboard.

#### Acceptance Criteria

1. WHEN the AutoGLM app is installed THEN the system SHALL recognize the built-in IME as an available input method
2. WHEN the user opens system input method settings THEN the system SHALL display "AutoGLM IME" in the list of available keyboards
3. WHEN the user enables the AutoGLM IME in settings THEN the system SHALL add it to the enabled input methods list
4. WHERE the AutoGLM IME is enabled THEN the system SHALL allow programmatic switching to this IME
5. WHEN the AutoGLM IME is active THEN the system SHALL NOT display any keyboard UI (invisible keyboard)

### Requirement 2: Programmatic Text Input via IME

**User Story:** As the AutoGLM application, I want to programmatically input text through the built-in IME, so that text can be reliably inserted into any target application.

#### Acceptance Criteria

1. WHEN the InputManager calls inputText() with a text string THEN the Built-in IME SHALL commit the text to the current input connection
2. WHEN text is committed through the IME THEN the Target App SHALL receive the text in its focused input field
3. WHEN the input field is not focused THEN the Built-in IME SHALL return an error indicating no active input connection
4. WHEN text contains special characters (emoji, Chinese, etc.) THEN the Built-in IME SHALL correctly encode and transmit all characters
5. WHEN text input completes successfully THEN the Built-in IME SHALL return a success status to the InputManager

### Requirement 3: Automatic IME Switching

**User Story:** As a user, I want the app to automatically switch to its built-in IME during task execution, so that I don't need to manually change input methods.

#### Acceptance Criteria

1. WHEN a task starts THEN the AutoGLM App SHALL save the current system input method identifier
2. WHEN a task starts THEN the AutoGLM App SHALL programmatically switch to the Built-in IME
3. WHEN a Type action is executed THEN the system SHALL use the Built-in IME for text input
4. WHEN a task completes or stops THEN the AutoGLM App SHALL restore the original system input method
5. IF IME switching fails THEN the AutoGLM App SHALL log the error and notify the user

### Requirement 4: IME-to-App Communication Protocol

**User Story:** As a developer, I want a reliable communication protocol between the InputManager and the Built-in IME, so that text input commands are correctly transmitted and executed.

#### Acceptance Criteria

1. WHEN InputManager needs to send text THEN the system SHALL use a broadcast or direct method call to communicate with the IME
2. WHEN the Built-in IME receives a text input request THEN the IME SHALL validate the input connection is active
3. WHEN the input connection is active THEN the Built-in IME SHALL call commitText() with the provided text
4. WHEN commitText() succeeds THEN the Built-in IME SHALL return success to the caller
5. IF commitText() fails THEN the Built-in IME SHALL return an error with diagnostic information

### Requirement 5: User Experience Improvements

**User Story:** As a user, I want to use my preferred keyboard for manual input while the app handles automated input seamlessly, so that I have a smooth user experience.

#### Acceptance Criteria

1. WHEN I type in the AutoGLM app's task input field THEN the system SHALL use my preferred system input method
2. WHEN I type in other apps manually THEN the system SHALL use my preferred system input method
3. WHEN AutoGLM executes a task THEN the system SHALL temporarily use the Built-in IME without affecting my manual input experience
4. WHEN a task completes THEN the system SHALL restore my preferred input method automatically within 1 second
5. WHEN I open the AutoGLM app THEN the system SHALL NOT require me to manually switch input methods

### Requirement 6: Environment Check Integration

**User Story:** As a user, I want the environment check to verify that the built-in IME is properly enabled, so that I can identify and fix configuration issues before running tasks.

#### Acceptance Criteria

1. WHEN environment check runs THEN the system SHALL verify the Built-in IME is enabled in system settings
2. IF the Built-in IME is not enabled THEN the system SHALL display a warning status with instructions
3. WHEN the user clicks the IME status indicator THEN the system SHALL provide a help dialog with setup instructions
4. WHERE the help dialog is shown THEN the system SHALL include a button to open system input method settings
5. WHEN the Built-in IME is properly enabled THEN the environment check SHALL display a success status

### Requirement 7: Backward Compatibility and Migration

**User Story:** As a developer, I want to maintain backward compatibility during the transition from ADB Keyboard to built-in IME, so that existing users can migrate smoothly.

#### Acceptance Criteria

1. WHEN the app detects ADB Keyboard is installed and enabled THEN the system SHALL continue to support it as a fallback option
2. WHEN both Built-in IME and ADB Keyboard are available THEN the system SHALL prefer the Built-in IME
3. WHEN migrating from ADB Keyboard THEN the system SHALL provide clear migration instructions to users
4. WHEN the Built-in IME is not enabled THEN the system SHALL check for ADB Keyboard as a fallback
5. WHEN neither input method is available THEN the system SHALL display clear error messages with setup instructions

### Requirement 8: Error Handling and Diagnostics

**User Story:** As a developer, I want comprehensive error handling and diagnostic logging, so that I can troubleshoot input-related issues effectively.

#### Acceptance Criteria

1. WHEN IME operations fail THEN the system SHALL log detailed error information including error codes and stack traces
2. WHEN input connection is null THEN the system SHALL log the current IME state and active application
3. WHEN IME switching fails THEN the system SHALL log the source and target IME identifiers
4. WHEN text input fails THEN the system SHALL include the text length and first/last characters in logs (for debugging)
5. WHEN diagnostic logging is enabled THEN the system SHALL record all IME state transitions and operations

### Requirement 9: Security and Privacy

**User Story:** As a user, I want assurance that the built-in IME only operates during AutoGLM tasks and doesn't capture my personal input, so that my privacy is protected.

#### Acceptance Criteria

1. WHEN the Built-in IME is active THEN the IME SHALL only process input requests from the AutoGLM application
2. WHEN the Built-in IME receives input from other sources THEN the IME SHALL ignore the input and log a security warning
3. WHEN the Built-in IME is not actively executing a task THEN the IME SHALL not intercept or log any user input
4. WHEN the Built-in IME processes text THEN the IME SHALL not store or transmit the text to any external service
5. WHEN the app is uninstalled THEN the system SHALL automatically remove the Built-in IME from available input methods

### Requirement 10: Performance and Reliability

**User Story:** As a user, I want text input to be fast and reliable, so that automated tasks complete efficiently without input failures.

#### Acceptance Criteria

1. WHEN text is input through the Built-in IME THEN the operation SHALL complete within 500 milliseconds
2. WHEN multiple text inputs occur in sequence THEN each input SHALL be processed independently without interference
3. WHEN the Target App is slow to respond THEN the Built-in IME SHALL wait up to 2 seconds before timing out
4. WHEN IME switching occurs THEN the switch SHALL complete within 1 second
5. WHEN text input fails THEN the system SHALL retry up to 2 times before reporting failure
