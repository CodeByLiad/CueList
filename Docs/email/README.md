# The sign-in emails

Supabase sends these, not the app, so they live in the project's dashboard rather than in the
build. These two files are the copies of record: edit them here, then paste them in.

## Why the first one had no code

Supabase's stock templates carry `{{ .ConfirmationURL }}` and nothing else, so the email says
"Confirm your email address" over a link and never mentions a code. The app asks for a code.
The variable that produces one is `{{ .Token }}`, and a template has to ask for it by name.

Both templates below carry the code **and** the link, so either way of signing in works.

## Which template is which

| Dashboard template | File | When it is sent |
| --- | --- | --- |
| **Confirm signup** | [`confirm-signup.html`](confirm-signup.html) | The first time an address is used |
| **Magic Link** | [`magic-link.html`](magic-link.html) | Every time after that |

Both are needed. A new address gets the first one; the same address a week later gets the
second. Changing only one leaves half the sign-ins broken.

## Putting them in

1. Open the project's **Authentication → Emails** page in the Supabase dashboard.
2. Pick **Confirm signup**.
3. Set the subject to:

   ```
   Your CueList code: {{ .Token }}
   ```

   The code in the subject line means it can be read from the notification without opening
   anything.
4. Switch the body editor to source/HTML and replace everything in it with the whole of
   `confirm-signup.html`.
5. Save, then do steps 2 to 4 again for **Magic Link** with `magic-link.html`.

Nothing in the app has to change, and nothing has to be rebuilt: the next email uses the new
template.

## The mark

`cuelist-mark.png` is the launcher icon at 216px, served to the email over
`https://raw.githubusercontent.com/CodeByLiad/CueList/main/Docs/email/cuelist-mark.png`.
A mail client that blocks images shows the word `CueList` in its place, which is why the
wordmark beside it is live text and not part of the picture.

The file has to stay at that path on `main` for the picture to load. Moving or renaming it
breaks the header of every email already sent.

## Checking one without sending it

Open either file in a browser. `{{ .Token }}` and `{{ .ConfirmationURL }}` will show as
themselves, which is enough to see the layout; swap in six digits to see it as it arrives.
