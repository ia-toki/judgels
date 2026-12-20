---
sidebar_position: 2
---

# Architecture

This page explains what a Judgels deployment consists of, and how its parts work together.

### Overview

A deployment has one **core** VM (virtual machine) and one or more **grader** VMs:

![A browser connects to Nginx in the core VM, which routes requests to the client and server apps. The server app uses MySQL, the local disk and RabbitMQ. Grader apps in the grader VMs exchange grading requests and results via RabbitMQ, and copy test data from the core VM disk.](img/architecture.svg)

### Machines

|VM|Runs|Minimum size|
|--|--|--|
|Core (exactly 1)|Nginx, client app, server app, MySQL, RabbitMQ|4 GB RAM, 2 CPUs|
|Grader (1 or more)|Grader app|2 GB RAM, 2 CPUs|

We find that this setup is sufficient for running a contest with around 100 contestants. To grade more submissions at the same time, [add more graders](/docs/operations/adding-graders).

The grader VMs must be able to reach the core VM via RabbitMQ (port 5672) and SSH.

### Apps

- **Client**: the web interface. Contestants join contests here, and admins manage the site in its **Admin** tab.
- **Server**: the API that the web interface calls. It does everything except grading programming submissions.
- **Grader**: compiles and runs programming submissions against the test data, and returns the verdicts.

### Domain

We need one domain (e.g. `mycontest.org`), pointing to the core VM. Nginx routes its requests:

- `/api/` goes to the server app.
- Everything else goes to the client app.

### How a programming submission is graded

1. The server app puts a grading request in a RabbitMQ queue.
1. A free grader app takes the request. If it does not have the latest test data of the problem, it copies the test data from the core VM.
1. The grader app grades the submission, and sends the result back through another RabbitMQ queue.
1. The server app takes the result, and saves the verdict.

### Where data is stored

All persistent data is in the core VM:

- **MySQL database**: users, contests, submission records and verdicts, and site settings.
- **Local disk**, in `/opt/judgels/server/var/data`: problems and lessons (including statements and test data), submission source files, contest files, and user avatars.

Back up both of them. The grader VMs only keep a copy of the test data, so they do not need backups.
