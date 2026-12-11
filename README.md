<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/orcheng-lockup-dark-en.svg">
    <img src="docs/brand/orcheng-lockup-light-en.svg" width="420" alt="Orcheng — Distributed Process Orchestration Engine">
  </picture>
</p>

# Orcheng · Distributed Process Orchestration Engine

English | [简体中文](README.zh-CN.md)

[![Stars](https://img.shields.io/github/stars/anyilanxin/kunpeng-engine?style=flat-square&logo=github)](https://github.com/anyilanxin/kunpeng-engine/stargazers)
[![Forks](https://img.shields.io/github/forks/anyilanxin/kunpeng-engine?style=flat-square&logo=github)](https://github.com/anyilanxin/kunpeng-engine/network/members)
[![Contributors](https://img.shields.io/github/contributors/anyilanxin/kunpeng-engine?style=flat-square&logo=github)](https://github.com/anyilanxin/kunpeng-engine/graphs/contributors)
[![Commit Activity](https://img.shields.io/github/commit-activity/m/anyilanxin/kunpeng-engine?style=flat-square&logo=github)](https://github.com/anyilanxin/kunpeng-engine/commits)
[![Release](https://img.shields.io/github/v/release/anyilanxin/kunpeng-engine?style=flat-square&logo=github)](https://github.com/anyilanxin/kunpeng-engine/releases)
[![Issues](https://img.shields.io/github/issues/anyilanxin/kunpeng-engine?style=flat-square&logo=github)](https://github.com/anyilanxin/kunpeng-engine/issues)

Orcheng is a distributed process orchestration engine: define business processes visually in [BPMN 2.0](https://www.omg.org/spec/BPMN/2.0.2/) and orchestrate them across microservices. A partitioned event log replicated with Raft makes every step replayable and fault-tolerant; sinks fan results out into the stores of your choice, so the engine runs without a relational database; stateless gateways front the broker cluster and throughput scales horizontally with partitions.

In one line: visibility into and control over business processes that span multiple microservices.

## Why the name

The name fuses the two things the engine does — **ORCH**estration plus **ENG**ine — into `ORCH + ENG`. The spelling carries a bilingual nod to the project's origin: the tail, **cheng**, is the pinyin of 程 ("process"), the word at the heart of process orchestration, so the name reads the same story in both languages.

It is pronounced **or-CHENG**, with the stress on the first syllable — a name meant to sit comfortably in both English and Chinese.

> Repository coordinates (the Maven group, image and distribution names) keep the previous identifier until the rename migration completes; features and documentation are unaffected.

## How it works

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/kunpeng-overview-dark-en.svg">
  <img src="docs/kunpeng-overview-light-en.svg" alt="How Orcheng works">
</picture>

Clients spread load dynamically across stateless gateways, which route each request to the leading partition of a Raft group. There the BPMN 2.0 engine executes processes and appends every step to the partition's event log; the same log fans out through multiple sinks into multiple external stores — resumable, and off the execution path. On the client side, a connector runtime hosts integrations as job workers: REST and script connectors out of the box, extensible via the SDK to Kafka, RocketMQ, email, and more.

**Why Orcheng?**

* Define processes visually in [BPMN 2.0](https://www.omg.org/spec/BPMN/2.0.2/)
* Choose your programming language
* Deploy with [Docker](https://www.docker.com/) and [Kubernetes](https://kubernetes.io/)
* Build processes that react to messages from [Kafka](https://kafka.apache.org/) and other message queues
* Scale horizontally to handle very high throughput
* Fault tolerance (no relational database required)
* Export process data for monitoring and analysis
* Engage with an active community

## Helpful Links

* [Documentation Home](./docs)
* [Getting Started: startup forms & port model](./docs/user-guide/getting-started.md)
* [Changelog](./CHANGELOG.md)
* [Distribution & Deployment](./dist/README.md)
* [Java Client SDK](./clients/client-java)
* [Sink Integration Guide (build your own exporter)](./docs/sink-integration.md)

## Star History

[![Star History Chart](https://api.star-history.com/svg?repos=anyilanxin/kunpeng-engine&type=Date)](https://star-history.com/#anyilanxin/kunpeng-engine&Date)

## Licenses

The repository is multi-licensed with **GNU-AGPL-3.0 as the default**: unless a directory is explicitly designated otherwise, all code is licensed under GNU-AGPL-3.0. A few directories use Apache-2.0 or MPL-2.0 instead — licensing follows the directory, so externally imported files without a header still fall under the license of the directory they live in. Full license texts are kept under [`licenses/`](./licenses/).

### 1. Use License

1. [APACHE-2.0](./licenses/APACHE-2.0.txt)
2. [GNU-AGPL-3.0](./licenses/GNU-AGPL-3.0.txt)
3. [MPL 2.0](./licenses/MPL-2.0.txt)

### 2. License Notice

1. The license of each directory is designated by this project; see [`licenses/`](./licenses) for the full texts. File headers only carry copyright attribution.
2. Please do not touch the copyright headers, we need to keep their copyright on their files. On new files we create, we
   will have our License headers with our copyright.
3. Where agreement compatibility permits, most of the files have been added with our own copyright header(We made
   extensive adjustments to the file to allow for quick iteration).

### 3. License Compliance Feedback

This repository incorporates and adapts multiple upstream projects. We make good-faith efforts to comply with every upstream license, but unintended violations may still exist (e.g., missing attribution or mis-designated licensing).

If you find a license violation, copyright misattribution, or any other compliance concern, please reach out:

1. Open a [GitHub Issue](https://github.com/anyilanxin/kunpeng-engine/issues/new)
2. Email anyilanxin@aliyun.com

We commit to verifying every report promptly and, once confirmed, fixing it within a reasonable timeframe (fixing attribution, re-designating the license, or removing the code) with the outcome published on the issue.
