# kunpeng-camunda-8-inbound-connector-email-watch Change Notes

[中文](./CHANGES.zh-CN.md)

The code in this directory originates from the Camunda Community Hub email-watch inbound connector
project — anything without a specific source note comes from there; parts originating from other
projects are the exception and carry their own separate source notes in their directories:

- Upstream repository: <https://github.com/camunda-community-hub/camunda-8-inbound-connector-email-watch>
- Source commit at import time (last upstream commit included): <https://github.com/camunda-community-hub/camunda-8-inbound-connector-email-watch/commit/18526bd219f640fdb841dfc9aa24808de13e85d9>
- Archived fork of the upstream repository (used as our code archive): <https://github.com/zxuanhong/camunda-8-inbound-connector-email-watch/commit/18526bd219f640fdb841dfc9aa24808de13e85d9>

This directory is an exception to the default source of the parent `connector/` tree (the Camunda
Connectors repository) — see [../../CHANGES.md](../../CHANGES.md).

## Why This Fork

Importing the project into this repository makes day-to-day maintenance and management easier, and
allows us to adapt it to our own engine — adjusting the code to our own needs and adding our own
files — without being constrained by the upstream release cadence.

## Changes in This Repository

1. The full content of the upstream repository root was extracted into this directory and preserved
   as-is at import time (the upstream single-module Maven project: `pom.xml`, `.github/` workflows
   and dependabot configuration, `renovate.json`, `element-templates/`, `img/`, `src/`, `LICENSE`,
   `README.md`); macOS `.DS_Store` files stay untracked via the repository `.gitignore`.
2. The imported Java and JSON sources were reformatted with this repository's Spotless configuration
   (googleJavaFormat / JSON formatting — formatting only, no semantic changes). Apart from that, no
   further modifications have been made so far; follow-up adjustments will be recorded here when
   they happen.

## Copyright and License Notes

- The upstream project is licensed under Apache 2.0.
- For newly added files, the applicable license is determined by the license header and copyright
  notice of each file.
