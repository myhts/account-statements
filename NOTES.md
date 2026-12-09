# Notes

How to run it is in the [README](README.md). Java paths below are under `src/main/java/com/example/accounts/`.

## Key decisions

The rules are the heart of this, so I kept them in one place: `statement/StatementRules.java`. It's a plain final
class with no Spring in it. One method decides a statement's status, the other decides whether the whole set can be
submitted. The service loads the data and asks it nothing else makes either call. It can be tested without relying on any external dependencies keeping it pure.

I don't store the status. Every read works it out from the statement date and today's date, so a statement goes
Outdated on the right morning without anything being written. Today comes from an injected `Clock` and is passed
into the rule, which means the tests can pin the date and check the boundary exactly.

On that boundary I take the three month limit to mean dated before today minus three calendar months. So a
statement from exactly three months ago still counts. A date in the future is rejected at upload.

You can submit when there's at least one account and nothing is Missing or Outdated. Anything that isn't Uploaded
is a blocker, and each blocker carries its provider's name so the screen can say what's wrong.

The disabled Submit button is just a convenience. The real check is on the server `POST /api/submission` has no
body, so there's nothing for the browser to fake. The server looks at its own data again and, if anything is
outstanding, replies 422 with the list of blockers, which the screen then shows.

The screen doesn't calculate anything itself. The accounts list comes back with each status already worked out,
plus `ready`, `total`, `canSubmit` and the blockers, and the screen just draws that. After every add, remove or
upload it fetches the list again. That way there's only one copy of the rules and it lives on the server.

To stop a provider being added twice the add panel only offers providers that don't have an account yet if a
request names one anyway, the service rejects the whole add with a 409 before saving anything and the table has a
unique column underneath as a backstop.

There are two tables. `Provider` is the list of known institutions and `Account` is what this client holds with
one of them. I made the link mMnyToOne, because in reality lots of accounts point at the same bank. "One account
per provider" is this client's rule, enforced by the unique column, and there's a comment in `account/Account.java`
explaining that. The statement is embedded in the account rather than having its own table, since an account only
ever has one and an upload replaces it.

The code is grouped by feature rather than by layer `account/`, `provider/` and `statement/`. `account` depends on
the other two and they don't depend on anything. 
The providers endpoint sits in `account/` because what it really
answers is which providers don't have an account yet?
Putting it in `provider/` would have made the two packages
depend on each other. It's one application, and I'd keep it that way at this size.

On the front end, everything that comes from the server goes through TanStack Query, so there's no `useEffect` for
fetching anywhere. `useState` is only used for things the screen owns, like the filter or which form is open. A
failed request is retried once, but never on a 4xx, because asking again won't change the answer.

Errors come back as problem details (400 bad input, 404 unknown id, 409 already added, 422 can't submit yet) and the
screen shows the server's message rather than making up its own.
The response structure for accounts
```
{
    "accounts": [
        {
            "id": 1,
            "providerId": 1,
            "providerName": "Barclays",
            "status": "UPLOADED",
            "statement": {
                "fileName": "barclays-statement.pdf",
                "statementDate": "2026-11-09"
            }
        },
        {
            "id": 2,
            "providerId": 2,
            "providerName": "HSBC",
            "status": "MISSING",
            "statement": null
        },
        {
            "id": 3,
            "providerId": 3,
            "providerName": "Vanguard",
            "status": "OUTDATED",
            "statement": {
                "fileName": "vanguard-statement.pdf",
                "statementDate": "2026-08-09"
            }
        },
        {
            "id": 4,
            "providerId": 4,
            "providerName": "Fidelity",
            "status": "UPLOADED",
            "statement": {
                "fileName": "fidelity-statement.pdf",
                "statementDate": "2026-11-25"
            }
        }
    ],
    "ready": 2,
    "total": 4,
    "canSubmit": false,
    "blockers": [
        {
            "providerName": "HSBC",
            "status": "MISSING"
        },
        {
            "providerName": "Vanguard",
            "status": "OUTDATED"
        }
    ]
}
```
providers
```
[
    {
        "id": 5,
        "name": "AJ Bell"
    },
    {
        "id": 6,
        "name": "Aviva"
    },
    {
        "id": 7,
        "name": "Hargreaves Lansdown"
    },
    {
        "id": 8,
        "name": "Legal & General"
    },
    {
        "id": 9,
        "name": "Lloyds Bank"
    },
    {
        "id": 10,
        "name": "Nationwide"
    },
    {
        "id": 11,
        "name": "NatWest"
    },
    {
        "id": 12,
        "name": "Santander"
    }
]
```


## Trade-offs

- The statement date is whatever the client types in. I reject future dates, but there's no way to tell a genuinely
  recent statement from an old one without real files, which were out of scope.
- H2 in memory nothing to install, but everything resets when the service restarts.
- Submitting is checked and confirmed, but not saved anywhere.
- "Today" is the server's date. Someone in a time zone ahead of the server could be told today's date is in the
  future for a few hours.
- Because I use calendar months, a statement can stay valid up to three days longer around the end of a short month.
- Re fetching the list after every action costs an extra request, but the screen can't drift out of step.  - Add and upload already return the list I chose not to use that so there's only one way the list gets read.
- Search and the status filter run in the browser. Fine for a handful of providers, not for thousands.
- Uploading replaces the old statement, so there's no history.
- Remove doesn't ask "are you sure?". Adding the provider back takes a second, and all you lose is a file name and
  a date.
- The API tests restart the app for each test. It's slower, but no test can leak data into another.
- The screen tests fake the server with MSW, so they test the screen, not the rules. The rules and the API have
  their own tests, and the Playwright test runs the whole thing for real.
- Gaps I know about on the screen: there's no success message after an upload (the row and the count change
  instead) while an action is running the button is disabled but nothing says so and when an add, remove or
  upload fails the list isn't re fetched, so a stale row can hang around until the next load.

## With more time

1. Real file uploads, with size and type limits, and the statement date taken from the document or checked by a person.
2. Save each submission and keep a history of uploads.
3. A proper database with migrations.
4. Sign in and multiple clients. The unique rule would become one account per client per provider.
5. Use the client's time zone for "today".
6. Limits on request sizes. Right now a file name over 255 characters causes a 500 instead of a 400, and there's no cap on how many provider ids you can send. The screen can't do either, but a hand-written request can.
7. Two people adding the same provider at the same moment currently gets a 500 from the unique column. That should be a 409.
8. Warn people before a statement expires.
9. Server side search and paging if the provider list gets long.
10. Run the screen and Playwright tests in CI (it only runs the service tests plus the screen's lint and build today), serve the built screen from Spring, and do a proper accessibility pass.

## AI

I used Claude Code with my own workflow, [claude-kits](https://github.com/myhts/claude-kits). It turned the spec
(issue #1) into small tickets [story points](https://github.com/myhts/account-statements/issues/1), agents wrote the code, and I reviewed every pull request myself each one has a
review record. Nine PRs carry the code. I tried to keep them under 400 changed lines, and two didn't make it: #9
(408, because of the retry rule) and #17 (599, the styling, mostly one 452-line stylesheet).

Things I caught or decided along the way: scrapping the first attempt as it added lots of features and things not needed for this task, changing the account to provider link from
one-to-one to many-to-one during review; noticing #15 had been merged into a branch instead of `main` and bringing
it over in #16; keeping the retry rule the automated review suggested; and leaving the 255-character issue as a
known gap rather than spending more time on it.

Tests: 22 on the service (7 for the rules, 14 through the API, 1 start-up check), 14 on the screen, and 1
Playwright test in a real browser.
