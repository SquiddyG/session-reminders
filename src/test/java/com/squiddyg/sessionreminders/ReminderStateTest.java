package com.squiddyg.sessionreminders;

import com.google.gson.Gson;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReminderStateTest
{
	@Test
	public void loginNoteWaitsForLoginAndRemainsUntilDone()
	{
		ReminderState note = new ReminderState();
		LoginReminderGate gate = new LoginReminderGate(false);
		note.queue("My gear is at Zulrah", false);
		assertFalse(gate.consume(true, true));
		assertFalse(note.isDue());
		// World hops never rearm the login gate.
		assertFalse(gate.consume(false, true));
		assertFalse(gate.consume(true, true));
		gate.onLoginScreen();
		assertTrue(gate.consume(true, true));
		assertTrue(note.observeLogin());
		assertFalse(note.observeLogin());
		assertTrue(note.isDue());
		note.clear();
		assertFalse(note.isPending());
		assertFalse(note.observeLogin());
	}

	@Test
	public void queuedAndDisplayedLoginNotesSurviveRestartAndEditingRequeues()
	{
		Gson gson = new Gson();
		ReminderState note = new ReminderState();
		note.queue("Original note", false);
		ReminderState pending = gson.fromJson(gson.toJson(note), ReminderState.class);
		pending.restore(false);
		assertFalse(pending.isDue());
		assertTrue(pending.observeLogin());
		ReminderState displayed = gson.fromJson(gson.toJson(pending), ReminderState.class);
		displayed.restore(false);
		assertTrue(displayed.isDue());
		displayed.queue("Updated for next time", false);
		assertFalse(displayed.isDue());
		assertEquals("Updated for next time", displayed.getMessage());
		assertTrue(displayed.observeLogin());
	}

	@Test
	public void separateLoginNotesDoNotAffectBankRemindersOrOtherAccounts()
	{
		ReminderState bank = new ReminderState();
		ReminderState firstAccount = new ReminderState();
		ReminderState secondAccount = new ReminderState();
		bank.queue("Restock", false);
		firstAccount.queue("First account note", false);
		secondAccount.queue("Second account note", false);
		firstAccount.observeLogin();
		firstAccount.clear();
		assertFalse(bank.isDue());
		assertTrue(bank.isPending());
		assertFalse(secondAccount.isDue());
		assertEquals("Second account note", secondAccount.getMessage());
	}

	@Test
	public void triggersOnceOnNextOpeningAndStaysDueUntilDone()
	{
		ReminderState state = new ReminderState();
		state.queue("  Restock tablets  ", false);
		assertFalse(state.observeBank(false));
		assertTrue(state.observeBank(true));
		assertFalse(state.observeBank(true));
		assertFalse(state.observeBank(false));
		assertTrue(state.isDue());
		assertEquals("Restock tablets", state.getMessage());
		assertFalse(state.observeBank(true));
		state.clear();
		assertFalse(state.isPending());
		assertFalse(state.isDue());
	}

	@Test
	public void queuedAtAnOpenBankWaitsForCloseAndReopen()
	{
		ReminderState state = new ReminderState();
		state.queue("Change spellbook", true);
		assertFalse(state.observeBank(true));
		assertFalse(state.observeBank(false));
		assertTrue(state.observeBank(true));
	}

	@Test
	public void editingADueReminderQueuesItAgain()
	{
		ReminderState state = new ReminderState();
		state.queue("Old", false);
		state.observeBank(true);
		state.queue("New", true);
		assertFalse(state.isDue());
		assertFalse(state.observeBank(true));
		state.observeBank(false);
		assertTrue(state.observeBank(true));
		assertEquals("New", state.getMessage());
	}

	@Test
	public void pendingAndDueRemindersSurviveSerialization()
	{
		Gson gson = new Gson();
		ReminderState original = new ReminderState();
		original.queue("Bring potions", true);
		String saved = gson.toJson(original);
		assertFalse(saved.contains("bankWasOpen"));
		ReminderState restored = gson.fromJson(saved, ReminderState.class);
		restored.restore(false);
		assertEquals("Bring potions", restored.getMessage());
		assertTrue(restored.observeBank(true));
		ReminderState due = gson.fromJson(gson.toJson(restored), ReminderState.class);
		due.restore(false);
		assertTrue(due.isDue());
		assertFalse(due.observeBank(true));
	}

	@Test
	public void invalidSavedDataResetsSafely()
	{
		ReminderState state = new Gson().fromJson("{\"message\":null,\"due\":true}", ReminderState.class);
		state.restore(false);
		assertFalse(state.isPending());
		assertFalse(state.isDue());
	}

	@Test(expected = IllegalArgumentException.class)
	public void blankReminderIsRejected()
	{
		new ReminderState().queue(" \n ", false);
	}

	@Test(expected = IllegalArgumentException.class)
	public void oversizedReminderIsRejected()
	{
		new ReminderState().queue("x".repeat(ReminderState.MAX_LENGTH + 1), false);
	}
}
