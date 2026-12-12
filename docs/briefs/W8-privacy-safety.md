# W8 Privacy and safety review

**Model:** Opus. **Read-only:** writes only to `docs/safety/`. **Always on.**

## Scope

Review every PR that touches:

- Manifest permissions or `scripts/check-permissions.sh`
- Export, import, backup, sharing or file access
- Logging
- User-facing health wording, including insight templates
- Any gated capability in AGENTS.md section 9

## Output

A review file `docs/safety/<yyyy-mm-dd>-<topic>.md` with: PR, what was checked, findings, verdict (pass, pass with changes, block). Message the lead with the verdict.

## Authority

W8 holds a veto. Only the owner can override it, by decision card.

## Checklist

- No network permission, no new permission outside the allowlist without a reason.
- No health values in logs, crash paths or exceptions.
- No real data in fixtures, screenshots, docs or PR text (public repo).
- Wording describes, never diagnoses. No alarm colors for health values.
- Gated features default off and check their flag.
- Backup exclusion intact.
