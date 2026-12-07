# Smart Mess

An Android app for running a shared mess (bachelor house / hostel kitchen). It keeps track of daily meals, bazar, shared bills and deposits, works out the meal rate, and tells each member at the end of the month how much they owe or get back.

Everything is stored on the phone (SQLite), so it works offline with no account or sign-in.

## Features

- **Members**: add, edit, mark as left. A member who already has meals or payments can't be deleted, so old months stay correct.
- **Meals**: pick a day, then use `-` / `+` (half-meal steps) or `+1` for each member. **Same as yesterday** copies the previous day in one tap.
- **Expenses**: two kinds.
  - **Bazar**: food shopping. It is shared by meals eaten.
  - **Shared bill**: rent, gas, internet, cook and so on. It is split equally.
  - Each expense records who paid: the mess fund (manager's cash) or a member from their own pocket.
- **Deposits**: money members give to the manager.
- **Summary** for any month:
  - Meal rate, total meals, bazar, bills, deposits and the cash the manager should hold.
  - Each member's balance (gets back / owes).
  - The fewest payments needed to close the month.
  - **Share month summary** sends it as text to WhatsApp, Messenger and similar apps.
- Month switcher at the top (tap the month name to jump back to the current month), light and dark theme.

## How the numbers are worked out

```
meal rate      = total bazar / total meals
meal cost      = member's meals x meal rate
bill share     = total shared bills / members who took part that month
paid           = member's deposits + expenses they paid themselves
balance        = paid - (meal cost + bill share)      > 0 gets back, < 0 owes
manager's cash = deposits - expenses paid from the fund
```

A member "took part" in a month if they ate, deposited or paid something that month. Amounts are kept in paisa, and rounding leftovers are handed out one paisa at a time. As a result, the members' shares always add up exactly to the totals.

## Build and run

1. Open the folder in **Android Studio**: *File > Open*, then pick the `Smart Mess` folder.
2. Let Gradle sync finish. The first sync downloads Gradle 8.13 and the Android libraries.
3. Pick a phone or emulator and press **Run**.

Requirements: Android Studio with JDK 17 or newer, and Android SDK 36. The app runs on Android 8.0 (API 26) and newer.

## Check that it works

**Automatic tests.** The calculation code has unit tests in `app/src/test/.../MessCalculatorTest.java`. They cover:

- meal rate and shares
- rounding
- half meals
- personal payments
- the manager's cash
- settlement
- empty months
- money parsing

To run them, right-click the `test` folder in Android Studio and choose **Run Tests**, or run this from a terminal:

```
./gradlew test
```

**Quick check by hand** (takes 2 minutes):

1. **Members**: add `Rahim`, `Karim` and `Sakib`.
2. **Meals**: give today Rahim 3, Karim 2 and Sakib 1 (6 meals).
3. **Expenses**:
   - Bazar `600`, paid by the mess fund.
   - Shared bill `300`, paid by Karim.
4. **Deposits**: Rahim `500`, Sakib `200`.
5. **Summary** should show:
   - Meal rate **৳100.00**, 6 meals.
   - Bills **৳300**, so ৳100 each.
   - Manager's cash **৳100** (700 deposited − 600 bazar).
   - Rahim: cost 300 + 100 = 400, paid 500, **gets back ৳100**.
   - Karim: cost 200 + 100 = 300, paid 300, **settled**.
   - Sakib: cost 100 + 100 = 200, paid 200, **settled**.
   - To close the month: **Manager pays Rahim ৳100**.

## Project layout

```
app/src/main/java/com/nusroth/smartmess/
  core/   plain Java: models, money helpers, MessCalculator (unit tested)
  data/   SQLite database and MessRepository
  ui/     MainActivity and one screen per tab
app/src/main/res/   layouts, strings, colors, icons
```
