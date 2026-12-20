---
sidebar_position: 1
---

# Adding graders

This page explains how to add more grader VMs to an existing deployment, so that more submissions can be graded at the same time.

1. Create the new VMs, with the same [requirements](../deployment/installation.md#prerequisites) as the existing ones.
1. Add their public IPs under the `[grader]` section in `env/hosts.ini`. We'll assume that they are `1.2.3.4` and `5.6.7.8`.
1. In `deployment/v5-ubuntu-24.04/ansible`, run the provision playbook, only for the new VMs:
   ```
   ansible-playbook -e @env/vars.yml playbooks/provision.yml --limit=1.2.3.4,5.6.7.8
   ```
1. Run the deploy playbook, only for the new VMs:
   ```
   ansible-playbook -e @env/vars.yml playbooks/deploy.yml --limit=1.2.3.4,5.6.7.8
   ```

The env directory must contain the original `judgels-grader` keypair, because the core VM only accepts graders that use it.

If the existing grader VMs have spare CPUs, we can also increase their [worker threads](../deployment/configuration.md#grading-worker-threads) instead.
