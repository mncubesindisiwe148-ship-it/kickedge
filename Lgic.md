This is how your app produces that table. The verdict logic is in AnalysisService.java.

What the section is

You type in the odds you see on Betway for a match. KickEdge compares them with its own probability for each outcome, built from past scores. The "Verdict on Betway prices" table is the result. It doesn't place bets and can't see Betway live, so the odds are whatever you typed.

The margin chips (above the table)

Each one reads like "1X2: margin 6.2%". That is the bookmaker's built-in profit margin on that market, also called the overround. If you add up the chance each Betway price implies, you get more than 100%, and the extra is their margin. A lower margin means better prices for you. A chip only appears if you entered every outcome of that market, for example all three of Home, Draw and Away.

The columns
Column	Meaning
Selection	The bet, such as "Liverpool to win" or "Over 2.5 goals". Small grey notes under it are warnings for that line, for example thin data or refunds on a draw.
Odds	The decimal price you typed in.
Model	KickEdge's own chance that this outcome happens, from team ratings built on your imported results.
Fair odds	The break-even price for the model's chance, which is 1 ÷ model probability, roughly. Odds above this are in your favour on the model's numbers, and odds below it are against you.
Market (no margin)	Betway's own view of the chance once their margin is stripped out. It shows - unless you entered all outcomes of that market.
EV per R1	Expected value: the average profit or loss for every R1 staked, if the model is right. +8% means R0.08 profit per R1 on average over many bets, and a negative number means a loss.
Stress EV	The same idea, but with the chance blended 60% model and 40% market. It checks whether the edge survives when you don't fully trust the model. If it turns negative, the "edge" was only the model disagreeing with the market.
Verdict	A summary label (explained next). Underneath it, Stake ~R… appears for VALUE lines when you entered a bankroll.
+ Slip / Log bet	Send the line to the accumulator tool, or save a bet you placed yourself to your journal.
The verdicts
VALUE: EV is at least +3%, both teams have at least 8 matches of data, and Stress EV is above zero. This is the only label that says the price looks good.
LEAN: EV is positive but didn't pass one of those tests, usually because the data is thin or the edge vanishes against the market. It's weak, so treat it with caution.
PASS: EV is zero or negative, which means the price is worse than the model thinks it should be.
Suggested stake

For VALUE lines only, it uses a quarter of the Kelly formula and caps the result at 5% of your bankroll. It's also capped by your Safer Play limit. Since it's a suggestion, you should size your own stake.

Worked example

Betway offers 1.80 on a team, and the model gives it 60%:

Fair odds: 1.67, so 1.80 beats it.
EV: 0.60 × 0.80 − 0.40 = +8%.
Stress EV: blending with a market view of 55% gives 58%, and 0.58 × 1.80 − 1 = +4.4%.
Verdict: VALUE, because the edge held up.
Please keep in mind
EV is an average: it describes many bets over time. Any single bet can still lose, and a VALUE label doesn't promise profit.
Past scores only: the model can't see injuries, suspensions, line-ups, rotation or motivation. The app warns about this, and edges above 25% usually mean something is missing. Check team news first.
Its quality: the model is only as good as the data you import. One season gives usable ratings, and several seasons are better. The Track Record page shows how its past predictions actually did.