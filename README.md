# UPI Tracker

A personal finance tracker for Android that records your UPI payments automatically and keeps your
account balances up to date. Built for a Poco M2 Pro (MIUI), works on any Android 8.0+ phone.

All data stays on the phone, in the app's local database. Nothing is uploaded anywhere.

## What it does

- **Captures payments automatically** from two sources:
  - **Bank SMS**: the SMS your bank sends for every UPI debit and credit (account number, amount, UPI reference and often the balance).
  - **UPI app notifications**: Google Pay, PhonePe, Paytm, BHIM, CRED, MobiKwik, Navi and super.money (adds readable payee names).
- **Merges duplicates**: one payment usually gives both an SMS and a notification. They are combined into one transaction when the UPI reference matches, or when the amount and direction match within 15 minutes.
- **Keeps balances right**: each account's balance = opening balance + money in − money out. When a bank SMS reports "Avl Bal", the account is set to match it (can be turned off).
- **Accounts**: created automatically from bank SMS ("SBI ••1234"), or add them yourself with a current balance.
- **Categories**: guessed from the payee (Swiggy → Food & Dining, Jio → Bills & Recharge…). When you change a payee's category, the app remembers it for next time.
- **Monthly summary**: money in, money out, net, spending by category and top payees for any month.
- **Fixing mistakes**: auto-captured entries are marked "to check" until you open and save them. You can edit the amount, direction, account, category, payee and date, or delete an entry; the original message is shown underneath so you can compare.
- **Manual entries** for cash or anything that wasn't captured.

## Install on your phone

1. Open the repository's **Actions** tab on GitHub, pick the latest successful **Build APK** run, and download the `upi-tracker-apk` artifact (a zip).
2. Unzip it and copy `app-release.apk` to your phone (or open the zip on the phone).
3. Tap the APK to install. Android asks you to allow installing from that app (Files / Chrome): allow it.
   MIUI may warn that the app is not from the Play Store and run a security scan. That is expected for apps you build yourself.

## First-time setup on the Poco M2 Pro (MIUI)

Open the app's **Settings** tab and follow the three steps:

1. **Allow SMS**, then tap **Import last 90 days** to pull in past bank messages.
2. **Turn on notification access** for "UPI Tracker".
3. **Keep it running**: MIUI stops background apps aggressively. Tap **Autostart** and enable UPI Tracker, then in **App info › Battery saver** choose **No restrictions**. Locking the app in the recent-apps screen (pull down on its card) also helps.

Then on **Home**, open the account that was created (or add one) and check that the balance matches your bank app. Set the **last 4 digits** of each bank account so SMS go to the right account.

## Limits (read this)

These come from how Android and the UPI apps work, not from bugs that can be fixed in this app:

- **There is no API to read UPI apps' transaction history.** Google Pay, PhonePe and Paytm keep their data private, and this app does not try to get around that. It only sees what is shown to you: SMS and notifications, from the moment permissions are on. Past history comes only from SMS still in your inbox.
- **Bank SMS is the reliable source.** Banks send an SMS for every UPI transaction. UPI apps don't always post a notification (Google Pay often notifies for money received but not always for money sent), and the wording changes with app updates.
- **Notifications don't say which bank account was used.** Notification-only transactions go to your *default* account until the matching bank SMS arrives and moves it to the right one. If you use several bank accounts, set the last 4 digits on each.
- **Balances are only as good as the messages.** If an SMS is missed (MIUI killed the app, SMS deleted, bank didn't send one), the balance drifts until the next SMS with "Avl Bal" corrects it, or you correct it by editing the account. Cash, card swipes, ATM withdrawals and NEFT/IMPS are captured only if your bank's SMS for them matches the parser.
- **Parsing is heuristic.** It is tested against the common SBI, HDFC, ICICI, Axis and Kotak formats and the usual Google Pay / PhonePe / Paytm notification texts, but formats vary. Wrong or missed entries can be fixed by hand; please send the message text (with numbers changed) so a test case can be added in `parser/src/test`.
- **Duplicates**: two identical payments (same amount, same payee) within 15 minutes, where only one has an SMS, may be merged into one. Transfers between your own accounts show as a debit in one and a credit in the other.
- **MIUI background limits**: without Autostart and "No restrictions", MIUI can stop the notification listener and SMS receiver, and payments made while it was stopped are missed (SMS ones can be recovered with **Import**).
- **Play Store**: Google Play restricts the SMS permission, so this app is meant to be installed directly (sideloaded), not published on Play as it is.
- Android 13+ phones may block notification access for sideloaded apps until you open *App info › ⋮ › Allow restricted settings*. The Poco M2 Pro runs Android 10–12, so this does not apply to it.

## Project layout

- `parser/`: pure Kotlin. SMS and notification parsing, duplicate matching and category guessing, with unit tests. No Android dependency, so tests run anywhere with `./gradlew :parser:test`.
- `app/`: the Android app (Kotlin, Jetpack Compose, Room).
  - `capture/`: `PaymentNotificationListener` (notifications), `SmsReceiver` (new SMS), `SmsCapture` (inbox import).
  - `data/`: Room database, `FinanceRepository` (merging, account matching, balance sync).
  - `ui/`: screens (Home, Transactions, Monthly, Settings, edit screens).

## Building

Needs JDK 17 and the Android SDK (API 34).

```
./gradlew :parser:test          # parser tests
./gradlew :app:assembleDebug    # app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions runs both on every push and pull request and uploads the APKs. Install `app-release.apk`.

### Signing and updates

Release APKs are signed with one fixed key stored as GitHub Actions secrets (it is never committed to this
repository). Because every build uses the same key and a higher version number, a new APK installs straight over
the old app and keeps all your data: download the newest `upi-tracker-apk`, open `app-release.apk`, tap **Update**.

One-time setup (repository **Settings › Secrets and variables › Actions › New repository secret**):

| Secret | Value |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | the keystore file, base64-encoded |
| `SIGNING_STORE_PASSWORD` | keystore password |
| `SIGNING_KEY_ALIAS` | key alias |
| `SIGNING_KEY_PASSWORD` | key password |

Keep a private backup of the keystore and passwords. If the key is lost, the next build can't update the installed
app, and you'd have to uninstall (losing data) to switch to a new key. Without these secrets CI still builds, but
with a temporary key that doesn't update earlier installs.

The build log's "Show release signing certificate" step prints the key's SHA-256 fingerprint, which should be the
same on every run.
