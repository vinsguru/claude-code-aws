# Designing an Architecture

## 1. Log In

The skill uses the AWS MCP server. If your session has expired, log in again:

```
aws login
```

## 2. Add the Skill

The `design-architecture` skill turns app requirements into an AWS design. Copy the `design-architecture` folder into your project's `.claude/skills/` folder, and the `requirements` folder into your project folder.

## 3. Design the Contact Form

A simple app: save data and send an email. Run the skill with the contact form requirements:

```
/design-architecture @requirements/01-contact-form.txt
```

You should see Claude ask about the choices the requirements leave open, then save an HTML file with diagrams, component notes, and a monthly cost estimate.

## 4. Design the Notes App

Users sign in and keep private notes. Run the skill with the notes app requirements:

```
/design-architecture @requirements/02-notes-app.txt
```

## 5. Design the Notes App with Docker

The same notes app, with different requirements.

```
/design-architecture @requirements/03-notes-app-with-docker.txt
```

You should see a very different design from step 4. The requirements drive the design.
