---
sidebar_position: 2
---

# Configuration

This page explains how to configure a Judgels deployment. There are two kinds of configuration:

- [Settings in the Admin tab](#settings-in-the-admin-tab), which take effect without redeploying.
- [Variables in `vars.yml`](#variables-in-varsyml), which need a redeploy.

### Settings in the Admin tab

Log in as `superadmin`, and go to the **Admin** tab, then **System** → **Settings**:

- **App**:
  - **Name** and **Slogan**: shown in the header.
  - **Announcement**: an optional message shown to all users.
  - **Footer**: the text shown at the bottom of the pages.
- **Home**:
  - **Banner**: shown on the home page.
- **Session**:
  - **Disable logout**: prevents users, except system admins, from logging out.
  - **Max concurrent sessions per user**: how many sessions a user can have at the same time. A negative number means no limit.

These are stored in the database, so redeploying does not change them.

### Variables in `vars.yml`

These are set in `env/vars.yml`. After changing them, we must [redeploy](#redeploying).

#### Grading worker threads

Each grader VM grades one submission at a time by default. To grade more at the same time, increase the number of worker threads:

```
grading_numWorkerThreads: 2
```

Set this to at most the number of CPUs in each grader VM.

#### Java JVM options

To set JVM options for the server and grader apps, e.g. their maximum memory, uncomment and edit these lines:

```
java_opts_judgels_server: -Xmx1g
java_opts_judgels_grader: -Xmx1g
```

#### Serving without HTTPS

By default, Nginx serves Judgels over HTTPS, with a certificate from Let's Encrypt. If the core VM cannot get a certificate, e.g. because it is on a local network that the internet cannot reach, we can serve Judgels over plain HTTP instead:

```
nginx_certbot_enabled: false
```

Judgels is then available at `http://<core VM IP>`. It is best to decide this before the first deployment.

#### Redeploying

In `deployment/v5-ubuntu-24.04/ansible`, run the deploy playbook:

```
ansible-playbook -e @env/vars.yml playbooks/deploy.yml
```
