---
sidebar_position: 1
---

# Installation

This page explains how to install Judgels step-by-step, using our Ansible playbooks. The playbooks deploy the Docker images of the apps to one core VM and one or more grader VMs. See [Architecture](/docs/architecture) for what each VM does.

### Prerequisites

We need:

- A **local workstation** to run the playbooks from, e.g. our own laptop. Install Git and [Ansible](https://docs.ansible.com/ansible/latest/installation_guide/intro_installation.html) on it. Install the full `ansible` package, because `ansible-core` alone does not have all the modules that the playbooks use.
- **VMs** running Ubuntu 24.04 LTS, which the workstation can access as `root` via SSH.
- A **domain** (e.g. `mycontest.org`), or a subdomain of one we already have (e.g. `contest.example.org`).

### Setting up the env directory

The env directory contains the parameters of our deployment. It consists of two files:

- `hosts.ini`: an [Ansible inventory](https://docs.ansible.com/ansible/latest/inventory_guide/intro_inventory.html) listing the VMs.
- `vars.yml`: the variables used by the playbooks, such as the domain and passwords.

To create it on the local workstation:

1. Clone the [Judgels repository](https://github.com/ia-toki/judgels). We'll assume that it is cloned to `~/judgels`.
1. Copy the example env directory. We'll assume that it is copied to `~/judgels-env`:
   ```
   cp -R ~/judgels/deployment/v5-ubuntu-24.04/ansible/env-example ~/judgels-env
   ```
1. Link it as `env` in the playbook directory:
   ```
   cd ~/judgels/deployment/v5-ubuntu-24.04/ansible
   ln -s ~/judgels-env env
   ```

We recommend tracking the env directory in version control, as the source of truth of our deployment.

:::caution
The env directory contains passwords and a private key. If we push it to a remote repository, the repository must be private.
:::

### Creating the VMs

1. Create one core VM and one or more grader VMs. See [Machines](/docs/architecture#machines) for their minimum sizes.
1. In `env/hosts.ini`, fill in the public IP of the core VM under `[core]`, and the public IPs of the grader VMs under `[grader]`, one per line. For example:
   ```
   [core]
   1.2.3.4 ansible_user=root

   [grader]
   5.6.7.8 ansible_user=root
   9.10.11.12 ansible_user=root
   ```

### Setting up the domain

Add a DNS A record for the domain, pointing to the public IP of the core VM.

Do this before running the playbooks, and check that the domain already resolves to the core VM (e.g. with `dig +short mycontest.org`). Otherwise, Let's Encrypt cannot issue the SSL certificate.

### Filling in `vars.yml`

In `env/vars.yml`, set the following variables:

|Variable|Value|
|--|--|
|`app_version`|The Judgels version to install, without the `v` prefix. Use the latest v5 version from the [releases](https://github.com/ia-toki/judgels/releases).|
|`nginx_domain`|The domain, e.g. `mycontest.org`.|
|`nginx_certbot_email`|Our email, used for obtaining the SSL certificate from Let's Encrypt.|
|`db_root_password`|The password of the MySQL `root` user.|
|`db_password`|The password that the server app uses to connect to MySQL.|
|`rabbitmq_password`|The password that the server and grader apps use to connect to RabbitMQ.|
|`superadmin_initialPassword`|The password of the initial `superadmin` user, which we will use to log in to Judgels.|

Use a different random string for each password.

If the VMs are accessed with an SSH key that is not in the default location, also add this line:

```
ansible_ssh_private_key_file: <path to the private key>
```

There are also some optional variables; see [Configuration](/docs/deployment/configuration).

### Running the playbooks

In `deployment/v5-ubuntu-24.04/ansible`:

1. Run the provision playbook, which installs the required packages in the VMs. We only need to run it once.
   ```
   ansible-playbook -e @env/vars.yml playbooks/provision.yml
   ```
   This also creates two new files in the env directory: `judgels-grader` and `judgels-grader.pub`. They are the keypair that the graders use to copy test data from the core VM. Keep them together with the other env files.
1. (Optional but recommended) Run the optimize playbook, which tunes Docker, MySQL and Nginx. We only need to run it once. We advise reading its tasks first, to see what it changes.
   ```
   ansible-playbook -e @env/vars.yml playbooks/optimize.yml
   ```
1. Run the deploy playbook, which installs Judgels itself. We will run it again whenever we change the configuration or upgrade Judgels.
   ```
   ansible-playbook -e @env/vars.yml playbooks/deploy.yml
   ```

### Verifying

1. Open `https://mycontest.org`, and verify that it does not show any error. This means that the web interface can access the API.
1. Log in as `superadmin`, with the password set in `superadmin_initialPassword`, and verify that the **Admin** tab is shown.
1. Create a programming problem in the **Admin** tab, submit a solution to it, and verify that it gets a verdict. This means that the graders work. If it stays pending, see [Troubleshooting](/docs/operations/troubleshooting).

Congratulations, you have just deployed Judgels successfully!

A fresh deployment starts with a placeholder name and home page. To customize them, see [Settings in the Admin tab](/docs/deployment/configuration#settings-in-the-admin-tab).
