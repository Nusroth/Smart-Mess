# Smart Mess

An Android app for running a shared mess (bachelor house / hostel kitchen). Everyone signs in, the manager records bazar, bills and deposits, members tick their own breakfast, lunch and dinner. At the end of the month the app works out the meal rate and shows who owes how much.

Built with Java, Material 3, Firebase Authentication and Cloud Firestore.

## Features

**Accounts and roles**
- Sign up with email and password, or continue with Google. Forgot-password email.
- The person who creates a mess is its **manager** and gets a 6-letter **mess code**. Others join with that code as **members**.
- The manager can change everything. A member can see everything but only tick their own meals. This is enforced on the server by `firestore.rules`, not just hidden in the app.
- Sign out, and members can leave a mess.

**Meals**
- Breakfast, Lunch and Dinner ticks for each member, for any day.
- Day totals for breakfast, lunch, dinner and all meals, plus the month total.
- **Same as yesterday** (manager) fills the day from the day before.
- **Meal history** (clock icon at the top): search a member by name, pick a day or see the whole month.

**Money**
- **Expenses**: *Bazar* (food, shared by meals eaten) or *Shared bill* (rent, gas, internet, cook; split equally). Each one records who paid: the mess fund or a member from their own pocket.
- **Deposits**: money members hand to the manager.

**Summary** (any month)
- Meal rate, total meals, bazar, bills, deposits and the cash the manager should hold.
- Each member's balance: gets back / owes / settled.
- The fewest payments that close the month, and a button to share the summary on WhatsApp or Messenger.

**Members**: add people who don't use the app, edit them, mark them as left. Anyone with saved records can't be deleted, so old months never change.

Changes show up on every phone straight away. Firestore also keeps a copy on the phone, so the app works offline and syncs later.

## How the numbers are worked out

```
meals          = breakfast + lunch + dinner ticks
meal rate      = total bazar / total meals
meal cost      = member's meals x meal rate
bill share     = total shared bills / members who took part that month
paid           = member's deposits + expenses they paid themselves
balance        = paid - (meal cost + bill share)      > 0 gets back, < 0 owes
manager's cash = deposits - expenses paid from the fund
```

"Took part" means the member ate, deposited or paid something that month. Amounts are kept in paisa, and rounding leftovers are handed out one paisa at a time. As a result, the shares always add up exactly to the totals.

## Set up and run

1. **Firebase file.** Copy `google-services.json` from your Firebase project (`smart-mess-7251e`, Android app `com.nusroth.smartmess`) into the `app/` folder. It is not in the repository on purpose.
2. **Firebase console** (https://console.firebase.google.com, open the project):
   1. **Authentication > Sign-in method**: turn on **Email/Password** and **Google**.
   2. **Firestore Database**: create the database if it doesn't exist yet.
   3. **Firestore Database > Rules**: replace everything with the contents of [`firestore.rules`](firestore.rules), then click **Publish**.
   4. **Project settings > Your apps > Android app > Add fingerprint**: add this SHA-1, then download `google-services.json` again and replace the one in `app/`. Without it, Google sign-in fails; email sign-in still works.
      - `9E:33:E1:B6:D7:4A:39:39:38:C0:6A:09:2B:22:67:78:C0:6D:9D:81`
      - It belongs to `app/debug.keystore`, a shared debug key in the repo, so every computer builds with the same SHA-1. Use your own key for a Play Store release.
3. **Android Studio**:
   1. *File > Open* the project folder and wait for Gradle sync.
   2. Pick a phone or emulator and press **Run**. On an emulator, use one with Google Play so Google sign-in works.

Requirements: Android Studio with JDK 17 or newer, and Android SDK 36. The app runs on Android 8.0 (API 26) and newer.

## Check that it works

### 1. Automatic tests (no phone needed)

The calculation and data logic lives in plain Java under `core/`. It has 18 unit tests:

- **`MessCalculatorTest`**: meal rate, rounding, half meals, personal payments, the manager's cash, settlement and empty months.
- **`MessDataTest`**: breakfast/lunch/dinner counts, month totals, history search by name and day, "same as yesterday", sorting, and the report.

To run them, right-click `app/src/test` in Android Studio and choose **Run Tests**, or run this from a terminal:

```
./gradlew test
```

All 18 should pass.

### 2. Full check on phones (about 10 minutes)

Use two accounts: a real phone plus an emulator, or one phone where you sign out and back in.

| # | Do this | You should see |
|---|---------|----------------|
| 1 | Open the app, tap **Create account**, fill in name, email, password | The "Start a new mess / Join a mess" screen says *Hi, your name* |
| 2 | Wrong password on the sign-in screen | "Email or password is wrong" under the password |
| 3 | **Start a new mess** named `Test Mess` | Main screen, title *Test Mess*, 5 tabs |
| 4 | Menu (⋮) > **Mess code** | A 6-letter code with a Share button |
| 5 | On the second phone, sign up (or **Continue with Google**) and **Join** with that code | Second phone opens *Test Mess* as a member |
| 6 | Manager: **Members > Add member** `Sakib` (no account) | Sakib shows "added by manager"; the second person shows "uses the app" |
| 7 | Member phone: **Members** tab | No *Add member* button, rows don't open |
| 8 | Manager: **Meals**, tick Breakfast, Lunch, Dinner for yourself; Lunch, Dinner for the member; Dinner for Sakib | Day totals: Breakfast 1, Lunch 2, Dinner 3, Total 6. The member's phone updates by itself |
| 9 | Member phone: **Meals** | Their own row is on top and can be ticked; other rows are greyed out |
| 10 | Manager: **Expenses > Add expense**: Bazar `600` paid by *Mess fund*; Shared bill `300` paid by the member | Header shows Bazar ৳600, shared bills ৳300 |
| 11 | Member phone: **Expenses** | Same list, no *Add expense* button |
| 12 | Manager: **Deposits**: yourself `500`, Sakib `200` | Header: Deposited ৳700 |
| 13 | **Summary** tab | Meal rate **৳100.00**, 6 meals, cash with manager **৳100**. You: cost ৳400, paid ৳500, **gets back ৳100**. Member and Sakib: **settled**. To close the month: **Manager pays you ৳100** |
| 14 | **Share month summary** | WhatsApp/Messenger opens with the summary text |
| 15 | Clock icon > **Meal history**, type part of a name, then pick a day, then tap ✕ | The list narrows by name, then to that day, then shows all days again |
| 16 | Next day on **Meals**, manager taps **Same as yesterday** | Yesterday's ticks are copied |
| 17 | Change month with the arrows, tap the month name | Other months are empty; tapping the name jumps back to this month |
| 18 | Turn on airplane mode, tick a meal, turn it off | The tick stays and appears on the other phone once online |
| 19 | Menu > **Sign out**, sign in again | Same mess opens straight away |

**Is the server really protecting the data?** In Firebase console > Firestore > Rules > **Rules Playground**:

1. Choose *update* on `/databases/(default)/documents/messes/YOURCODE/expenses/x`.
2. Turn on *Authenticated* and enter the member's UID. You can find it in Authentication > Users.
3. Run it. The result should be **Denied**.
4. Run it again with the manager's UID. The result should be **Allowed**.

### Features of the earlier version and where they are now

| Earlier version | Now |
|-----------------|-----|
| Email log in / sign up, Google sign-in, log out | Sign-in screens, **Continue with Google**, menu > Sign out |
| Admin / member roles | Manager (creates the mess) and members (join with code), enforced by `firestore.rules` |
| Add meal with breakfast / lunch / dinner checkboxes | **Meals** tab: Breakfast, Lunch, Dinner for each member |
| Meal dashboard with breakfast, lunch, dinner and total counts for a date | Top of the **Meals** tab |
| Meal history with member search and date | Menu > **Meal history** |
| Member list, inactive members, reactivate | **Members** tab: mark as left / turn *Still in the mess* back on |
| Expense list and add expense (member, details, amount, date) | **Expenses** tab (paid by, note, amount, date, bazar or bill) |
| Calculation summary | **Summary** tab, plus per-member balances and settlement |
| Home: today's meals, total expenses, member count | **Meals** (today), **Expenses** header, **Members** header |

## Project layout

```
app/src/main/java/com/nusroth/smartmess/
  core/   plain Java: models, MessData, MessCalculator, money (unit tested)
  data/   Firebase: Accounts (sign-in, create/join mess) and MessStore (live Firestore data)
  ui/     sign-in screens, main screen with 5 tabs, meal history
app/src/main/res/   layouts, strings, colors, icons
firestore.rules     who can read and change what
```
