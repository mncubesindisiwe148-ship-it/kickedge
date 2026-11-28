# KickEdge

Soccer probability and value-bet analysis for people who bet on Betway or Hollywoodbets.
**Spring Boot 3 (Java 21) API + Angular 19 front end + PostgreSQL.**

KickEdge does not place bets and is not affiliated with any bookmaker. The user types in the odds they see,
and KickEdge tells them what those odds are worth.

## What makes it different

| Feature | What it does |
|---|---|
| **Dixon-Coles score model** | Time-weighted attack/defence ratings per team, shrunk toward league average, turned into a full scoreline distribution. Prices 1X2, double chance, draw-no-bet, BTTS and totals from one grid. |
| **Margin X-ray** | Enter every outcome of a market and see the bookmaker's built-in margin, plus margin-free "fair" probabilities (power method, which handles the favourite-longshot bias). |
| **Stress-tested value** | A line is only called `VALUE` if the edge survives blending the model 60/40 with the de-margined market, and both teams have enough match history. Otherwise it is `LEAN` or `PASS`. |
| **Accumulator lab** | Combined odds, true chance of landing, "1 in N", and which leg is costing the most. Flags correlated same-match legs. |
| **Public track record** | Pre-kickoff probabilities are frozen and graded (Brier score, skill vs naive forecaster, calibration plot). The model can be seen to be wrong. |
| **Bet journal with CLV** | Logs bets placed elsewhere; tracks ROI and closing-line value, the best early indicator of real skill. |
| **Safer play** | Self-set daily/weekly/monthly stake limits (tighten instantly, loosen after 24 h), cooling-off, self-exclusion enforced server-side, helplines. Stake suggestions are capped by the user's own limits. |

## Run it locally (demo data)

```bash
# terminal 1 - API on :8080 (in-memory H2, synthetic "DEMO" league, admin admin@kickedge.local / ChangeMe-Now-12345)
cd backend && mvn spring-boot:run

# terminal 2 - Angular on :4200, proxied to the API
cd frontend && npm install && npm start
```

The `DEMO` league is **synthetic**, generated at start-up, and only exists in the `dev` profile.

## Deploy

```bash
cp .env.example .env     # fill in every value; JWT secret: openssl rand -base64 48
docker compose up -d --build
```

The `prod` profile requires a JWT secret and a PostgreSQL database, disables demo data, and the app refuses to
start without a strong secret. Put a TLS-terminating proxy in front of the `web` container (port 8081).

## Loading real data

Admin → Import accepts CSV in the football-data.co.uk layout (`Date, HomeTeam, AwayTeam, FTHG, FTAG`, optional
`Div`). Import a season or two of results per league, then upcoming fixtures, then enter scores after matches
(or import them again). Models refit automatically.

## Before you launch commercially (not done for you)

1. **Compile and run the tests.** The Spring layer and Angular app were written in an environment with no network,
   so they have **not been compiled or run**. Run `mvn verify` and `npm run build`, and expect to fix some
   small errors. Only the prediction engine (`com.kickedge.engine`) was compiled and tested.
2. **Data licence.** Check that your results/fixtures source permits commercial use. Free CSV sources often do not.
3. **Legal.** Have a South African lawyer review gambling-advertising rules, POPIA (appoint an information
   officer, publish a real privacy policy), consumer-protection terms, and use of the Betway / Hollywoodbets names.
   `legal.component.ts` is placeholder text. If you add affiliate links, disclose them and keep 18+ messaging.
4. **Payments.** The `PRO` plan exists (unlimited analyses, longer slips) but **no payment provider is wired up**;
   an admin flips plans by hand. Integrate PayFast/Stripe and a webhook before charging.
5. **Verify helplines.** Confirm the numbers and URLs in `Compliance.java` are current.
6. **Email.** There is no email verification or password reset yet. Add both before opening registration widely.
7. **Security.** Rate limiting is per instance (in memory); add gateway-level limits if you scale out.
   Move the JWT from local storage to an httpOnly cookie if your threat model requires it.
8. **Model honesty.** The model sees only past scores. Say so (the UI does), watch the track-record page, and do not
   market it as "guaranteed" or "sure" anything.

## Layout

```
backend/   Spring Boot API   (engine/ = pure-Java model, no framework)
frontend/  Angular 19 app    (standalone components, signals, lazy routes)
docker-compose.yml  .env.example
```

Main endpoints: `POST /api/auth/{register,login}`, `GET /api/fixtures`, `GET /api/model/matchup`,
`POST /api/analysis/evaluate`, `POST /api/slip/evaluate`, `/api/bets`, `/api/safe-play/*`,
`GET /api/track-record`, `/api/admin/*` (ADMIN only).
