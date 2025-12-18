# Requirements Document

## Introduction

This document specifies the requirements for migrating the Open-AutoGLM Python project to a native Android application. The Android Phone Agent system enables AI-powered automation of Android phone interactions through Accessibility Services, replacing the PC-dependent ADB approach with a fully standalone mobile solution.

## Glossary

- **Phone Agent System**: The complete Android application that orchestrates AI-driven phone automation
- **Accessibility Service**: Android system service that provides device control capabilities without root access
- **Model Client**: Component responsible for communicating with AI model APIs
- **Action Handler**: Component that executes parsed actions on the device
- **Device Controller**: Component that manages device-level operations through Accessibility Service
- **Screenshot Manager**: Component that captures screen content
- **Input Manager**: Component that handles text input and gestures
- **Agent Context**: The conversation history maintained between the AI model and the agent
- **Step**: A single iteration of the agent loop (capture screen, call model, execute action)
- **Sensitive Operation**: Actions requiring user confirmation (e.g., payments, deletions)
- **Takeover**: Manual user intervention required for tasks like login or captcha
- **Floating Window**: A system overlay window that displays information while other apps are in use
- **Overlay Permission**: Android permission required to draw windows on top of other applications

## Requirements

### Requirement 1

**User Story:** As a user, I want the agent to capture screen state and understand current context, so that the AI can make informed decisions about what actions to take.

#### Acceptance Criteria

1. WHEN the agent executes a step THEN the Phone Agent System SHALL capture a screenshot of the current screen
2. WHEN the agent captures a screenshot THEN the Phone Agent System SHALL obtain the current foreground application package name
3. WHEN screen information is collected THEN the Phone Agent System SHALL encode the screenshot as base64 for transmission to the AI model
4. WHEN the screenshot capture fails THEN the Phone Agent System SHALL handle the error gracefully and report the failure

### Requirement 2

**User Story:** As a user, I want the agent to communicate with AI models via API, so that intelligent decisions can be made about phone automation tasks.

#### Acceptance Criteria

1. WHEN the agent needs a decision THEN the Model Client SHALL send the conversation context and screenshot to the configured AI model API endpoint
2. WHEN the Model Client sends a request THEN the Model Client SHALL include proper authentication headers with the API key
3. WHEN the AI model responds THEN the Model Client SHALL parse the response into thinking and action components
4. WHEN the API call fails THEN the Model Client SHALL retry with exponential backoff up to 3 attempts
5. WHEN all retries fail THEN the Model Client SHALL return a descriptive error message

### Requirement 3

**User Story:** As a user, I want the agent to execute various device actions, so that tasks can be automated on my phone.

#### Acceptance Criteria

1. WHEN the Action Handler receives a tap action THEN the Device Controller SHALL perform a tap gesture at the specified coordinates
2. WHEN the Action Handler receives a swipe action THEN the Device Controller SHALL perform a swipe gesture from start to end coordinates
3. WHEN the Action Handler receives a text input action THEN the Input Manager SHALL input the specified text into the focused field
4. WHEN the Action Handler receives a back action THEN the Device Controller SHALL perform the system back gesture
5. WHEN the Action Handler receives a home action THEN the Device Controller SHALL perform the system home gesture
6. WHEN the Action Handler receives a launch app action THEN the Device Controller SHALL launch the specified application by package name
7. WHEN the Action Handler receives a long press action THEN the Device Controller SHALL perform a long press gesture at the specified coordinates
8. WHEN the Action Handler receives a double tap action THEN the Device Controller SHALL perform two tap gestures in rapid succession
9. WHEN an action execution fails THEN the Action Handler SHALL return an error result with a descriptive message

### Requirement 4

**User Story:** As a user, I want the agent to run iteratively until task completion, so that complex multi-step tasks can be accomplished.

#### Acceptance Criteria

1. WHEN the agent starts a task THEN the Phone Agent System SHALL initialize the agent context with a system prompt
2. WHEN the agent executes a step THEN the Phone Agent System SHALL add the current screen state to the context
3. WHEN the agent receives an action from the model THEN the Phone Agent System SHALL execute the action and continue to the next step
4. WHEN the agent receives a finish action THEN the Phone Agent System SHALL terminate the task loop
5. WHEN the agent reaches the maximum step count THEN the Phone Agent System SHALL terminate the task loop
6. WHEN a step completes THEN the Phone Agent System SHALL add the model response to the conversation context

### Requirement 5

**User Story:** As a user, I want to configure the agent with my API credentials and preferences, so that I can use my own AI model services.

#### Acceptance Criteria

1. WHEN the user opens the configuration screen THEN the Phone Agent System SHALL display input fields for base URL, model name, and API key
2. WHEN the user saves configuration THEN the Phone Agent System SHALL persist the settings to SharedPreferences
3. WHEN the user starts a task THEN the Phone Agent System SHALL load the saved configuration
4. WHEN required configuration is missing THEN the Phone Agent System SHALL display an error message to the user

### Requirement 6

**User Story:** As a user, I want to see the agent's thinking process and actions in real-time, so that I can understand what the agent is doing.

#### Acceptance Criteria

1. WHEN the agent receives a model response THEN the Phone Agent System SHALL display the thinking text in the log view
2. WHEN the agent executes an action THEN the Phone Agent System SHALL display the action type and parameters in the log view
3. WHEN a step completes THEN the Phone Agent System SHALL append the step result to the log view
4. WHEN the task finishes THEN the Phone Agent System SHALL display a completion message in the log view

### Requirement 7

**User Story:** As a user, I want the agent to handle errors gracefully, so that failures don't crash the application.

#### Acceptance Criteria

1. WHEN a network error occurs THEN the Phone Agent System SHALL display the error message and allow retry
2. WHEN an action parsing error occurs THEN the Phone Agent System SHALL treat the response as a finish action with the raw content
3. WHEN an action execution error occurs THEN the Phone Agent System SHALL log the error and continue to the next step
4. WHEN the Accessibility Service is not enabled THEN the Phone Agent System SHALL display instructions to enable it

### Requirement 8

**User Story:** As a user, I want to control task execution, so that I can start, stop, and monitor agent tasks.

#### Acceptance Criteria

1. WHEN the user clicks the start button THEN the Phone Agent System SHALL begin executing the specified task
2. WHEN the user clicks the stop button THEN the Phone Agent System SHALL cancel the current task execution
3. WHEN a task is running THEN the Phone Agent System SHALL disable the start button and enable the stop button
4. WHEN a task completes or is stopped THEN the Phone Agent System SHALL enable the start button and disable the stop button

### Requirement 9

**User Story:** As a developer, I want the codebase to maintain logical equivalence with the Python implementation, so that proven agent logic is preserved.

#### Acceptance Criteria

1. WHEN the agent builds messages THEN the Phone Agent System SHALL construct message format identical to the Python implementation
2. WHEN the agent parses actions THEN the Action Handler SHALL support all action types from the Python implementation
3. WHEN the agent manages context THEN the Phone Agent System SHALL maintain conversation history in the same structure as Python
4. WHEN coordinates are converted THEN the Action Handler SHALL use the same relative-to-absolute conversion formula as Python

### Requirement 10

**User Story:** As a user, I want the agent to work on Android 7.0 and above, so that it supports a wide range of devices.

#### Acceptance Criteria

1. WHEN the application is installed THEN the Phone Agent System SHALL run on devices with Android API level 24 or higher
2. WHEN screenshot capture is requested on API 33+ THEN the Screenshot Manager SHALL use AccessibilityService.takeScreenshot
3. WHEN screenshot capture is requested on API 24-32 THEN the Screenshot Manager SHALL use MediaProjection API as fallback

### Requirement 11

**User Story:** As a user, I want sensitive operations to require confirmation, so that the agent doesn't perform dangerous actions without my approval.

#### Acceptance Criteria

1. WHEN an action contains a confirmation message THEN the Action Handler SHALL prompt the user for confirmation before executing
2. WHEN the user confirms a sensitive operation THEN the Action Handler SHALL proceed with the action execution
3. WHEN the user cancels a sensitive operation THEN the Action Handler SHALL abort the action and return a cancellation result

### Requirement 12

**User Story:** As a user, I want to manually take over when needed, so that I can handle tasks like login or captcha that require human intervention.

#### Acceptance Criteria

1. WHEN the agent encounters a takeover action THEN the Action Handler SHALL pause execution and notify the user
2. WHEN the user completes manual intervention THEN the Action Handler SHALL resume agent execution
3. WHEN a takeover is requested THEN the Phone Agent System SHALL display the takeover message to the user

### Requirement 13

**User Story:** As a user, I want to monitor agent execution through a floating window, so that I can leave the app and observe the agent working on other screens.

#### Acceptance Criteria

1. WHEN the application starts THEN the Phone Agent System SHALL check if SYSTEM_ALERT_WINDOW permission is granted
2. WHEN overlay permission is not granted THEN the Phone Agent System SHALL display a prompt to guide the user to grant the permission
3. WHEN the user starts a task with overlay permission granted THEN the Phone Agent System SHALL display a semi-transparent floating window overlay
4. WHEN the floating window is displayed THEN the Floating Window SHALL show real-time agent logs with 50% transparency
5. WHEN the user navigates to other apps THEN the Floating Window SHALL remain visible on top of all applications
6. WHEN the floating window is displayed THEN the Floating Window SHALL be draggable to any position on the screen
7. WHEN the user taps the floating window THEN the Floating Window SHALL expand to show full log details
8. WHEN the task completes or is stopped THEN the Phone Agent System SHALL automatically hide the floating window
9. WHEN the floating window is shown THEN the Floating Window SHALL display a close button to manually dismiss it
