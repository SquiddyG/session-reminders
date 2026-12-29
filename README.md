# Session Reminders

A simple RuneLite reminder plugin with a saved goal checklist, login reminders and next-bank messages.

Pick up where you left off with a saved goal checklist, a reminder on login, or a message for your next bank visit.

## Status

Version 0.2.1 is ready for manual in-game testing. It has **not been submitted to the RuneLite Plugin Hub**.

Renamed from Next Bank Reminder. Saved goals, ticks and bank reminders use the same account storage, so existing progress is preserved. Enable **Session Reminders** in the development client's plugin list after updating if needed.

## Goals and login reminders

1. Open the envelope sidebar and select **Goals**.
2. Enter a goal title, such as **Get the drop**.
3. Enter steps in order, one per line. For example:
   - Get 60 Thieving
   - Get 60 Herblore
   - Complete the required quest
   - Kill the enemy until the drop
4. Leave **Remind me on login** checked and click **Save goal**.
5. Tick each step off yourself. The first unfinished step becomes the current step.

Saving shows the current step on screen. On future logins it appears again if **Remind me on login** is enabled. **Dismiss for this session** hides the overlay without completing anything; **Show current step** brings it back. A completed goal stops producing reminders. World hops and reconnects that do not return to the login screen do not start a fresh reminder.

One goal is saved per account, with up to 20 steps. Titles can contain 80 characters and each step can contain 240. Completion is entirely manual; the plugin does not detect skill levels, quests or drops. Steps can be unticked if needed.

To edit a goal, change the title or step lines and click **Save goal**. Unchanged step text keeps its tick even when reordered; renamed steps start unfinished. Duplicate step text is matched in its original occurrence order. **Clear goal** removes the saved goal and its progress.

Goals, ticks and the login-reminder preference survive logout and restarts and are kept separate for each account. Unsaved edits are drafts, so save them before logging out. Enabling the plugin while already logged in does not count as a new login; use **Show current step** or log out and back in to check the reminder.

## How it works

1. Open the envelope icon in the RuneLite sidebar while logged in and select **Bank**.
2. Enter a reminder (up to 240 characters).
3. Click **Remind me next bank**.
4. The next time you open your bank, your message appears in an on-screen overlay.
5. Click **Done** in the sidebar to dismiss it.

You can edit a queued reminder and click **Update for next bank**, or cancel it. Updating a reminder queues it again for a future bank opening.

If you queue a reminder while the bank is already open, it waits until you close and reopen the bank. Reminders use the standard bank interface; deposit boxes and raid storage do not trigger them.

Pending and displayed bank reminders survive logout and client restarts. Each RuneScape account has its own reminder, stored through RuneLite's account profile configuration. RuneLite may sync this configuration if you use its settings sync. The plugin makes no direct network requests. Existing v0.1.0 bank reminders are preserved. If both reminders are visible, the bank message is shown first; dismiss it in the Bank tab to see the current goal step.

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

Automated tests cover bank-opening transitions, checklist progress and editing, saved state, invalid data, login reminder gating, sidebar controls and overlay text wrapping.

Before release, manually check:

- Save a goal, tick steps and verify the overlay advances to the first unfinished step.
- Log out and back in; verify the current goal step is shown once for that login.
- Dismiss the goal reminder, world-hop and verify it stays dismissed; log out fully and back in to show it again.
- Disable **Remind me on login**, save and log in again; verify no goal reminder appears.
- Finish every step and verify no further reminder appears. Untick a step and use **Show current step** to restore it.
- Edit and reorder steps, checking unchanged steps retain completion; restart and switch accounts to check saved progress stays separate.
- Clear the goal and verify the bank reminder is unaffected.
- Queue a message away from the bank, open the bank, and dismiss it using **Done**.
- Queue at an open bank; verify it waits for a close and reopen.
- Edit or cancel a queued reminder.
- Log out and back in, then restart the client, checking pending and displayed reminders survive.
- Switch accounts and verify reminders stay separate.
- Confirm deposit boxes do not trigger reminders, and disabling the plugin removes its sidebar and overlay.

Bank openings are checked once per game tick. On enabling the plugin or restoring an account while a bank is already open, a pending reminder waits for the next close and reopen.

## Scope

One goal checklist and one bank reminder per account. Plugin Hub submission will wait until manual testing is complete and the repository owner requests it.
