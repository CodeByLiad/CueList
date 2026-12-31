# The sign-in emails

**These templates cannot be installed on this project as it stands.** They are kept because
they become usable the moment any of the three conditions below is met.

## Why they cannot be installed

Supabase's own words, from the auth docs:

> On the Free plan, projects created on or after June 3, 2026 can't change email templates
> while they use the built-in email service. This applies to the dashboard and to the
> Management API, which returns an `entitlement_required` error.

This project was created on 6 October 2026 and is on the Free plan with the built-in mailer,
so the Subject and Body fields are locked. The dashboard says so above them: *"Set up custom
SMTP to edit templates."* A personal access token does not get around it — the Management API
enforces the same rule.

Any of these three unlocks them:

- **Custom SMTP** ([guide](https://supabase.com/docs/guides/auth/auth-smtp)). Free with Brevo
  or Resend. It also lifts the built-in mailer's few-messages-an-hour limit, which is the other
  reason to want it.
- **The Send Email hook**, which hands sending to an edge function.
- **A paid plan.**

## What the app does instead

The stock email carries a link and no code. Since 0.4.5 the app registers `cuelist://auth` and
asks Supabase to send the browser back there once it has accepted the token, so tapping **Sign
in** in the stock email lands in CueList with the session already made. No template needed.

That needs one thing in the dashboard, under **Authentication → URL Configuration → Redirect
URLs**:

```
cuelist://auth
```

Without it Supabase ignores the app's `redirect_to` and falls back to the project's Site URL,
which belongs to a different app entirely. Adding a redirect URL does not disturb the Site URL
or anything else on the project.

Typing the six-digit code still works wherever a code exists, and pasting the whole link into
the code field works today: the app reads `token=` and `type=` out of it.

## Which template is which

| Dashboard template | File | When it is sent |
| --- | --- | --- |
| **Confirm signup** | [`confirm-signup.html`](confirm-signup.html) | The first time an address is used |
| **Magic Link** | [`magic-link.html`](magic-link.html) | Every time after that |

Both carry `{{ .Token }}` for the code and `{{ .ConfirmationURL }}` for the link, so either way
of signing in works. Both are needed: a new address gets the first, the same address a week
later gets the second, and changing only one leaves half the sign-ins on the stock template.

## Putting them in, once they are unlocked

1. Open **Authentication → Emails**.
2. Pick **Confirm signup**.
3. Set the subject to `Your CueList code: {{ .Token }}`, so the code can be read from the
   notification without opening anything.
4. Switch the body editor to source/HTML and replace all of it with `confirm-signup.html`.
5. Save, then do 2 to 4 again for **Magic Link** with `magic-link.html`.

Nothing has to be rebuilt: the next email uses the new template.

## The mark

`cuelist-mark.png` is the launcher icon at 216px, served to the email over
`https://raw.githubusercontent.com/CodeByLiad/CueList/main/Docs/email/cuelist-mark.png`.
A mail client that blocks images shows the word `CueList` in its place, which is why the
wordmark beside it is live text and not part of the picture.

The file has to stay at that path on `main` for the picture to load.

## Checking one without sending it

Open either file in a browser. `{{ .Token }}` and `{{ .ConfirmationURL }}` show as themselves,
which is enough to see the layout; swap in six digits to see it as it arrives.
