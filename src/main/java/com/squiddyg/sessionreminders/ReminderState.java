package com.squiddyg.sessionreminders;

/** Shared saved message state; bank visibility is only a session observation. */
final class ReminderState
{
	static final int MAX_LENGTH = 240;
	private String message = "";
	private boolean due;
	private transient boolean bankWasOpen;

	String getMessage()
	{
		return message;
	}

	boolean isDue()
	{
		return due;
	}

	boolean isPending()
	{
		return !message.isEmpty();
	}

	void restore(boolean bankOpen)
	{
		// Reject malformed saved data without losing the ability to queue a new note.
		if (message == null || message.trim().isEmpty() || message.length() > MAX_LENGTH)
		{
			clear();
		}
		bankWasOpen = bankOpen;
	}

	void queue(String text, boolean bankOpen)
	{
		String trimmed = text == null ? "" : text.trim();
		if (trimmed.isEmpty() || trimmed.length() > MAX_LENGTH)
		{
			throw new IllegalArgumentException("Enter a reminder of 1–240 characters.");
		}
		message = trimmed;
		due = false;
		bankWasOpen = bankOpen;
	}

	boolean observeBank(boolean bankOpen)
	{
		boolean opened = bankOpen && !bankWasOpen;
		bankWasOpen = bankOpen;
		if (opened && isPending() && !due)
		{
			due = true;
			return true;
		}
		return false;
	}

	boolean observeLogin()
	{
		if (isPending() && !due)
		{
			due = true;
			return true;
		}
		return false;
	}

	void clear()
	{
		message = "";
		due = false;
	}
}
