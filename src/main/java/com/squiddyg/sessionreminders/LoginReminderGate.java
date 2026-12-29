package com.squiddyg.sessionreminders;

/** Wait for a login-screen visit, then one logged-in tick with an account profile. */
final class LoginReminderGate
{
	private boolean awaitingLogin;

	LoginReminderGate(boolean awaitingLogin)
	{
		this.awaitingLogin = awaitingLogin;
	}

	void onLoginScreen()
	{
		awaitingLogin = true;
	}

	boolean consume(boolean loggedIn, boolean profileReady)
	{
		if (!awaitingLogin || !loggedIn || !profileReady)
		{
			return false;
		}
		awaitingLogin = false;
		return true;
	}
}
