package com.squiddyg.sessionreminders;

import org.junit.Test;
import static org.junit.Assert.*;

public class LoginReminderGateTest
{
	@Test
	public void waitsForTheLoggedInAccountAndFiresOnlyOnce()
	{
		LoginReminderGate gate = new LoginReminderGate(true);
		assertFalse(gate.consume(false, false));
		assertFalse(gate.consume(true, false));
		assertFalse(gate.consume(false, true));
		assertTrue(gate.consume(true, true));
		assertFalse(gate.consume(true, true));
	}

	@Test
	public void worldHopsAndReconnectsWithoutLoginScreenDoNotRearmIt()
	{
		LoginReminderGate gate = new LoginReminderGate(true);
		assertTrue(gate.consume(true, true));
		assertFalse(gate.consume(false, true));
		assertFalse(gate.consume(true, true));
		gate.onLoginScreen();
		assertTrue(gate.consume(true, true));
	}

	@Test
	public void enablingWhileAlreadyLoggedInWaitsUntilNextLogin()
	{
		LoginReminderGate gate = new LoginReminderGate(false);
		assertFalse(gate.consume(true, true));
		gate.onLoginScreen();
		assertTrue(gate.consume(true, true));
	}
}
