# Security

## Reporting a vulnerability

Please do not open a public issue for a security problem. Use GitHub's private
vulnerability reporting on this repository (Security > Report a vulnerability)
so it can be fixed before details are public.

Include what you did, what happened, and the app version shown in Kith. Do not
attach real snaps, captions, friendship passwords, invite codes or Google
account data. A synthetic reproduction is enough.

## What is in this repository

- Source code, Firestore rules, tests and public policy pages.
- No Firebase project configuration (`google-services.json`), no signing key,
  no `.env` file and no service account. These are gitignored and were never
  committed.

## How access actually works

- Kith's Firebase project is private to its owner.
- Firestore rules decide who may read or write data; the app and the rules are
  both part of the trust boundary.
- Media is encrypted on the device before upload. A Drive file without the
  friendship password is ciphertext.
- A Firebase API key found in a distributed APK is an identifier, not an
  authorization secret. Abuse protection belongs in rules and App Check, not in
  hiding the key.

## Before making a fork public

Forking the code does not give you access to the original Firebase project,
Drive folders or data. If you deploy your own copy, create your own Firebase
project, Drive OAuth client and signing key. Never commit them.
