# Session Reminders

A simple RuneLite reminder plugin with saved goal checklists, next-login notes, last-session recaps and next-bank messages.

Pick up where you left off with a saved goal checklist, a reminder on login, or a message for your next bank visit.

## Status

Version 0.5.0 is ready for manual in-game testing. It has **not been submitted to the RuneLite Plugin Hub**.

Renamed from Next Bank Reminder. Saved goals, ticks and bank reminders use the same account storage, so existing progress is preserved. Enable **Session Reminders** in the development client's plugin list after updating if needed.

## Next-login note

1. Open the envelope sidebar and select **Login**.
2. Write one short note, such as **My gear is at Zulrah** (up to 240 characters).
3. Click **Remind me next login**.
4. Log out fully and log back in. Your note appears on screen.
5. Click **Done** in the Login tab to dismiss and delete it.

The note waits for your next full login; saving it does not display it immediately, and world hops do not trigger it. Pending and displayed notes survive logout and client restarts. A displayed note stays until you click Done, including on later logins if you leave it undismissed. There is one note per account, saved through the same RuneLite profile configuration as your other reminders.

Use **Update for next login** to edit and requeue a note, or **Cancel note** to remove it before it appears. This note is independent of your goal checklist and its login-reminder setting. Enabling the plugin while already logged in does not trigger a queued note; a note already displayed before disabling it stays displayed after re-enabling.

## Last-session recap

On your next login, a short recap shows your previous recorded session's:

- Total XP gained, with a breakdown by skill.
- Real skill levels gained, with starting and ending levels. Temporary boosts and virtual levels are excluded.
- Specific quest log entries that changed from unfinished to finished while you played, detected automatically through RuneLite's quest states. No checklist entry is required.
- Number and names of checklist steps you completed during that session and left ticked, labelled **manual** so they are separate from verified quest completions.

Open **Recap** in the envelope sidebar for the full breakdown. **Dismiss recap** hides the overlay for the current session; **Show recap** brings it back. The overlay shows details for up to three skills, three quests and three completed steps, shortening long step names; the tab shows the full lists. The first recorded session has no earlier recap to display. Recaps recorded before v0.3.1 retain their totals, but step names that were never recorded cannot be recovered. Recaps recorded before v0.4.0 explicitly say automatic quest tracking was unavailable.

Quest tracking starts with a baseline after login or enabling the plugin. Quests already finished at that point are excluded. The plugin observes changes during play; it does not infer quest completion from checklist text, quest-point totals or chat messages. RuneLite's quest entries include miniquests and named subquests, which are reported under their own names. Coverage follows the quests exposed by the RuneLite API version used by this build. Quest checks run on the client thread after a game tick, with variable changes combined into at most one scan per tick.

Automatic quest tracking does not tick off your manual checklist. For example, completing **Cook's Assistant** in game records that quest even without a checklist; ticking a note called **Complete Cook's Assistant** only records a manual step. Quests completed while the plugin is disabled or on another client are not added retrospectively.

A full logout, client close or plugin disable ends the recorded session. World hops and reconnects that do not return to the login screen continue the same session. If you enable the plugin midway through a session, tracking starts at that point.

Only progress observed while this plugin is running is counted. XP earned on mobile, another client or while the plugin is disabled is excluded. Each account retains one previous recap and a checkpoint of its current session. If the client exits unexpectedly, the next run recovers the last saved checkpoint; progress after that checkpoint may be missing. Recaps use the same RuneLite profile configuration and sync behaviour as goals and reminders.

Unticking a step removes it from that session's completed count, and re-ticking it counts only once. Steps already complete at the start of a session are not counted again. Editing or deleting a completed step does not erase the completion already recorded for the session.

The recap appears on login independently of the goal's **Remind me on login** checkbox. If several overlays are pending, bank messages appear first, then your next-login note, then the recap, then the current goal step. Dismiss each in its corresponding tab to reveal the next.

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

Automated tests cover bank-opening transitions, checklist progress and editing, saved state and migration, invalid data, login reminder gating, sidebar controls, overlay text wrapping, recap totals/session boundaries, RuneLite quest-state reads and automatic quest transitions.

Before release, manually check:

- Save a note in **Login**, world-hop and verify it stays queued. Fully log out and back in; verify it appears and **Done** clears it permanently.
- Edit a displayed note; verify it waits for the following full login. Restart and switch accounts to check pending notes persist separately.
- Complete a quest with no matching checklist entry, wait for the next game tick, then fully log out and back in. Verify its specific name appears under **Quest log completions (automatic)** and older completed quests are absent.
- Tick a checklist step named after a quest you have not completed; verify it only appears in the manual checklist section.
- Earn a known amount of XP, gain a level if practical, and tick a checklist step. Log out fully and back in; verify the recap totals and skill breakdown.
- Dismiss the recap, world-hop and verify it stays dismissed; reopen it with **Show recap**.
- Untick and re-tick a new step, then relog; verify it counts once. A step already completed before the session should not count again.
- Restart the development client and switch accounts, checking recap totals remain separate and no offline XP is included.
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

One goal checklist, one next-login note, one bank reminder and one previous-session recap per account. Plugin Hub submission will wait until manual testing is complete and the repository owner requests it.
