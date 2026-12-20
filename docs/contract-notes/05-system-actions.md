# HOME role request

The implementation follows the contract and starts the role request with
FLAG_ACTIVITY_NEW_TASK. Please verify the prompt on Android 17. A role controller
that expects a calling activity for a result may immediately cancel this request
without throwing, so the exception fallback would not open Home settings.
If reproduced, launch the role request from the host via the Activity Result API
without FLAG_ACTIVITY_NEW_TASK. Keep Home settings as the non-activity fallback.
