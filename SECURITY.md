# Security Policy

## Supported versions

| Version | Supported |
|---------|-----------|
| 1.0.x   | Yes       |

## Reporting a vulnerability

Please **do not open a public issue** for security problems.

Report privately through GitHub Security Advisories on the project repository
("Security" tab → "Report a vulnerability"), or contact the maintainers by email if the
address is published in the repository.

Include:
- the affected version and component,
- reproduction steps,
- impact (data leak, file overwrite, crash…),
- any suggested fix.

You can expect an acknowledgement within a few days. Because AstoScan processes documents
locally, vulnerabilities of interest include path traversal in export/storage code,
inadvertent network access, unsafe document parsing, and permission misuse.

AstoScan runs fully offline by design. If you find any code path that sends user data
elsewhere, treat it as a critical vulnerability.

## Scope

- This project's code (app/, imageprocessing/).
- Not in scope: issues in third-party dependencies (report them upstream), or problems
  requiring a rooted/compromised device.

## Disclosure

Once a fix is available, the advisory is published and the reporter is credited unless
they prefer to stay anonymous.
