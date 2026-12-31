# Judgels glossary

Judgels is a platform where authors write problems and lessons; users solve the problems in contests and in training, and read the lessons in training. It runs as three apps: the server, which does everything except grading programming submissions; the grader, which does that grading; and the client, the web app that users, authors and admins use.

## Layers

**Catalog**:
The problems and lessons that exist independently of any contest or training, ready to be hosted in containers.
_Avoid_: Resource, Sandalphon

**Host**:
The part of Judgels that hosts catalog problems and lessons for users: contest, which hosts problems, or training, which hosts both. Each host puts them into its containers and owns whatever organizes them.

**Submission**:
A user's answer to a problem, or to one item of a bundle problem, made in a container. It is graded when it is made and again on each regrade; its latest grading gives its current verdict.

**Grading**:
Checking an answer against its problem to produce a verdict.

**System**:
The site itself, apart from anything it hosts: its users, their sessions and its settings. It is what the system admin manages.
_Avoid_: Jophiel

## Catalog

**Problem**:
A task users solve, with its statements, editorials and tags. It is either a programming problem or a bundle problem.

**Programming problem**:
A problem solved by submitting source code, graded against its test data.

**Bundle problem**:
A problem made of items (multiple-choice, short-answer or essay questions, plus statement-only items), each answered on its own.

**Lesson**:
A piece of reading material with its statements. It is a catalog entry like a problem, though only training hosts lessons, which is why the training admin manages them.

**Problem author**:
The user who created the problem. There is exactly one.

**Problem partner**:
A problem writer whom the author or a problem admin lets see and edit the problem.

**Problem setter**:
A user credited on a problem as its writer, developer, tester or editorialist. It is only a credit and gives no access; that comes from being the author or a partner.

**Test submission**:
A submission an author makes against their own problem while writing it, outside any host.

## Hosts

**Contest**:
The host for time-boxed events in which contestants solve contest problems. Each contest is a single container.
_Avoid_: Uriel

**Training**:
The host for self-paced practice, the sibling of contest. It has no single root: its containers are chapters and problem sets, organized by a curriculum, courses and archives. Being the public face of the site, it also owns account registration, where guests create their own users, and password reset by email; without training, only admins create users.
_Avoid_: Jerahmeel

**Curriculum**:
The single program that frames all courses, shown above the course list.

**Course**:
An ordered sequence of chapters.

**Chapter**:
A unit of chapter lessons and chapter problems, which courses include under an alias.

**Archive**:
A group of problem sets, such as the past editions of one competition.

**Problem set**:
A set of catalog problems hosted together in an archive, such as the problems of one past contest.
In code it is two words (`ProblemSet`, `problemSet`), but text shown in the UI says "problemset".

**Container**:
A place where catalog problems and lessons are hosted under an alias, and where submissions are made: a contest, a chapter or a problem set. A test submission's container is the problem itself.

**Contest problem**, **chapter problem**, **problem set problem**, **chapter lesson**:
A catalog problem or lesson hosted in that container under an alias, with the settings the container gives it.

**Contest module**:
An optional feature or rule turned on for one contest, some with their own config, e.g. registration, clarifications, frozen scoreboard, virtual contest or division.

**Division**:
A range of ratings that a contest can be limited to through its division module. Division 1 is the highest.

**Unofficial contestant**:
A contestant from a higher division than the contest's, when the contest allows them. They get no rank on the scoreboard, and the contest doesn't change their rating.

## Grading

**Grading request**:
The problem, language and source files sent to the grader to grade a programming submission.

**Grader**:
The separate app that takes grading requests for programming problems and returns verdicts.

**Grading engine**:
How a programming problem is graded: batch, functional, interactive or output-only.

## System

**User**:
A person with an account on the site, who signs in and holds roles and a rating.

**Profile**:
The public face of a user, shown wherever their username appears: username, country and rating.

**Session**:
A user's login, from signing in until they log out or it expires.

**Actor**:
The user making the current request, with the roles they hold; a guest when the request is anonymous.

**Setting**:
A site-wide option the system admin sets, such as the site's name and slogan or how many sessions a user may hold at once.

## Site roles

**Contest admin**:
A user who can create and manage every contest, and applies the rating changes of contests.

**Problem admin**:
A user who can see, create and manage every problem, and chooses the problem writers. A problem admin can do everything a problem writer can.

**Problem writer**:
A user who can create problems, and see and edit the problems they author or are a partner on. Not the writer among a problem's setters.

**Training admin**:
A user who manages training, including every lesson.

**System admin**:
A user who manages every user, the admin roles users hold and the site settings.
_Avoid_: User admin, account admin

**Superadmin**:
The built-in user, created when the server first starts, who holds every admin role and cannot lose them. It holds the `SUPERADMIN` role, which implies every other role.
_Avoid_: Root, super user

## Contest roles

Each applies to a single contest, unlike the contest admin role. A manager can do what a supervisor can.

**Contest manager**:
A user who runs the contest: its settings, problems and people. Only contest admins choose its managers.

**Contest supervisor**:
A user who watches over the contest, and manages only the parts they are given permission for, e.g. clarifications or submissions.

**Contestant**:
A user who takes part in the contest. Managers and supervisors can't register themselves as contestants.
