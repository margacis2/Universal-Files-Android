# Security Policy

## Scope & Threat Model

**Universal Files** is an offline-only Android application with zero network permissions (`INTERNET` is not declared), zero analytics, and zero background data collection. All file and folder access is explicitly initiated by the user through Android's Storage Access Framework (SAF) and system `DocumentsUI` intents.

Universal Files does **not** use root, ADB, Shizuku, or security bypasses to circumvent Android's scoped storage protections.

## Supported Versions

Security fixes are provided for the latest release on the default branch.

## Reporting a Vulnerability

If you discover a security issue (for example, an exported component vulnerability, unsafe URI handling, path traversal in document URI parsing, or unintended permission leakage):

1. **Do not** open a public GitHub issue with exploit details before maintainers have had a chance to investigate.
2. Report the issue privately via GitHub Security Advisories ("Report a vulnerability" in the repository's **Security** tab).
3. Include:
   - Affected Android API level(s) and device/OEM if applicable
   - Steps to reproduce or minimal proof-of-concept
   - Expected vs. actual security behavior

We aim to acknowledge reports within 72 hours and coordinate a fix and disclosure timeline with the reporter.
