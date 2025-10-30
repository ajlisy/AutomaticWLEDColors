# Automatic WLED Colors (Hubitat App)

Sets WLED effect colors based on current events using OpenAI. Outputs are exposed via a child virtual device (no Maker API needed). The app also emits location events and stores values in app state.

## Inputs
- OpenAI API Key
- Base prompt (pre-populated from spec)
- Base JSON payload (pre-populated from spec)
- Run frequency in days (default 1)
- Daily run time (default 7:00 AM hub time)
 

## Outputs
- Child device attributes:
  - `wledJson`: compact JSON string
  - `lastUpdate`: human-readable timestamp

- Also sent as Location Events (`wled_json`, `wled_last_update`) and stored in `state`.

## Child device outputs (recommended)
- In the app preferences, ensure "Create/update child device with outputs" is enabled (default).
- After the first run (or pressing "Done"), a child device named "Automatic WLED Colors" will appear with attributes `wledJson` and `lastUpdate`.
- In Rule Machine, create a trigger on Custom Attribute:
  - Device: the child device
  - Attribute: `wledJson` (or `lastUpdate`)
  - Trigger: changed

## Notes on Scheduling
- If frequency = 1 day: the app runs daily at the configured time.
- If frequency > 1 day: the app schedules a one-time run for the next occurrence at the configured time plus N days and reschedules similarly after each run.

## Default Prompt and Payload
The defaults mirror the spec and are embedded in the app. You can replace them in preferences at any time.

## Security
- API keys are stored in app preferences.
- All HTTP calls are local to the hub and OpenAI; TLS is used for OpenAI.

## Troubleshooting
- If no output is produced or the model returns invalid JSON, the app falls back to the Base JSON payload and logs a warning.
- Check Live Logs for details on OpenAI call status and Maker API updates.


