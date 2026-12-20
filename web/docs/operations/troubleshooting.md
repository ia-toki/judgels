---
sidebar_position: 2
---

# Troubleshooting

This page lists where to look when debugging issues in a Judgels deployment: the containers, config files, logs and queues of each part.

### Core VM

- The following Docker containers must be running (check via `docker ps`):
  - `judgels-client`
  - `judgels-server`
  - `rabbitmq`
- To tail running container logs: `docker logs --tail=100 -f <container name>`
  - e.g.: `docker logs --tail=100 -f judgels-server`

### Judgels client

- Judgels client serves a static React app as the web interface, including the **Admin** tab.
- `/opt/judgels/client/var/` is a mounted volume:
  - Config file is located at `/opt/judgels/client/var/conf/judgels-client.js`.
    - Values are populated from `vars.yml` during deployment.

### Judgels server

- Judgels server serves the API endpoints.
- `/opt/judgels/server/var/` is a mounted volume:
  - Config file is located at `/opt/judgels/server/var/conf/judgels-server.yml`.
    - Values are populated from `vars.yml` during deployment.
  - Data files are located at `/opt/judgels/server/var/data/`.
  - Log files are located at `/opt/judgels/server/var/log/`.

### Nginx

- The site config file is located at `/etc/nginx/sites-available/judgels`, or `/etc/nginx/sites-available/judgels-http` if `nginx_certbot_enabled` is `false`.

### MySQL

- Database name: `judgels`
- Database username: `vars.yml` -> `db_username`
- Database password: `vars.yml` -> `db_password`
- phpMyAdmin is available at `http://<core VM IP>:8080`, if it was installed with the `playbooks/deploy-phpmyadmin.yml` playbook
- To check MySQL status: `service mysql status`

### RabbitMQ

- The management web interface is available at `http://<core VM IP>:15672`.
- To check the current grading queue, log in to the management web interface above using the credentials from `vars.yml` -> {`rabbitmq_username`, `rabbitmq_password`}, then click the Queues tab.
- Judgels uses the following queues:
  * `judgels-grading-request`: grading requests, sent by the server and consumed by the graders.
  * `judgels-grading-response-problem`, `judgels-grading-response-contest`: grading results, sent by the graders and consumed by the server.

### Grader VM

- `judgels-grader` Docker container must be running (check via `docker ps`).
- To tail running grader logs: `docker logs --tail=100 -f judgels-grader`.

### Judgels grader 

- `/opt/judgels/grader/var/` is a mounted volume:
  - Config file is located at `/opt/judgels/grader/var/conf/judgels-grader.yml`.
    - Values are populated from `vars.yml` during deployment.
  - Log files are located at `/opt/judgels/grader/var/log/`.
- Judgels grader uses [Isolate](https://www.ucw.cz/moe/isolate.1.html) as the sandbox for grading submissions:
  - The Isolate binaries are located at `/judgels/isolate/bin` in the Docker container.
  - The Isolate boxes are located at `/var/local/lib/isolate/<box id>` in the Docker container.
  - For example, to check active boxes:
    ```
    docker exec -it judgels-grader ls /var/local/lib/isolate
    ```
