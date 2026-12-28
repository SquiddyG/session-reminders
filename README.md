# Next Bank Reminder

A simple RuneLite plugin that shows your custom message the next time you open your bank.

Remember something halfway through a trip? Leave yourself a message for when you get back.

## Status

Version 0.1.0 is ready for manual in-game testing. It has **not been submitted to the RuneLite Plugin Hub**.

## How it works

1. Open the envelope icon in the RuneLite sidebar while logged in.
2. Enter a reminder (up to 240 characters).
3. Click **Remind me next bank**.
4. The next time you open your bank, your message appears in an on-screen overlay.
5. Click **Done** in the sidebar to dismiss it.

You can edit a queued reminder and click **Update for next bank**, or cancel it. Updating a reminder queues it again for a future bank opening.

If you queue a reminder while the bank is already open, it waits until you close and reopen the bank. Reminders use the standard bank interface; deposit boxes and raid storage do not trigger them.

Pending and displayed reminders survive logout and client restarts. Each RuneScape account has its own reminder, stored through RuneLite's account profile configuration. RuneLite may sync this configuration if you use its settings sync. The plugin makes no direct network requests.

## Examples

- Grab more teleport tablets.
- Change spellbook before the next trip.
- Restock potions before heading back.

## Build and run

Requires JDK 11. The Gradle wrapper is included.

```sh
./gradlew build
./gradlew run
```

On Windows use `gradlew.bat build` and `gradlew.bat run`.

The development launcher loads this plugin into a normal RuneLite development client. Login is manual and uses the regular game servers. The plugin only displays reminders; it does not interact with the game for you.

## Testing

Automated tests cover bank-opening transitions, editing, persistence, invalid messages, sidebar controls and overlay text wrapping.

Before release, manually check:

- Queue a message away from the bank, open the bank, and dismiss it using **Done**.
- Queue at an open bank; verify it waits for a close and reopen.
- Edit or cancel a queued reminder.
- Log out and back in, then restart the client, checking pending and displayed reminders survive.
- Switch accounts and verify reminders stay separate.
- Confirm deposit boxes do not trigger reminders, and disabling the plugin removes its sidebar and overlay.

Bank openings are checked once per game tick. On enabling the plugin or restoring an account while a bank is already open, a pending reminder waits for the next close and reopen.

## Scope

One reminder per account, with no extra settings. An optional delay may be considered later. Plugin Hub submission will wait until manual testing is complete and the repository owner requests it.
