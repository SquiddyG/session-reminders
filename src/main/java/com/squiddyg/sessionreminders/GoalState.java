package com.squiddyg.sessionreminders;

import java.util.ArrayList;
import java.util.List;

/** One manually maintained goal per account. */
final class GoalState
{
	static final int MAX_STEPS = 20;
	static final int MAX_TITLE_LENGTH = 80;
	private String title = "";
	private List<Step> steps = new ArrayList<>();
	private boolean remindOnLogin = true;

	static final class Step
	{
		private String id = java.util.UUID.randomUUID().toString();
		private String text;
		private boolean done;

		Step(String text, boolean done)
		{
			this.text = text;
			this.done = done;
		}

		String getText() { return text; }
		boolean isDone() { return done; }
	}

	String getTitle() { return title; }
	List<Step> getSteps() { return java.util.Collections.unmodifiableList(steps); }
	boolean isRemindOnLogin() { return remindOnLogin; }
	boolean hasGoal() { return !steps.isEmpty(); }

	GoalState copy()
	{
		GoalState copy = new GoalState();
		copy.title = title;
		copy.remindOnLogin = remindOnLogin;
		for (Step step : steps)
		{
			Step item = new Step(step.text, step.done);
			item.id = step.id;
			copy.steps.add(item);
		}
		return copy;
	}

	String stepId(int index)
	{
		return index >= 0 && index < steps.size() ? steps.get(index).id : null;
	}

	java.util.Set<String> completedIds()
	{
		java.util.Set<String> ids = new java.util.HashSet<>();
		for (Step step : steps)
		{
			if (step.done) { ids.add(step.id); }
		}
		return ids;
	}

	int currentIndex()
	{
		for (int i = 0; i < steps.size(); i++)
		{
			if (!steps.get(i).done)
			{
				return i;
			}
		}
		return -1;
	}

	String reminder()
	{
		int index = currentIndex();
		return index < 0 ? null : title + "\nStep " + (index + 1) + " of " + steps.size() + ": " + steps.get(index).text;
	}

	void update(String newTitle, String lines, boolean login)
	{
		String cleanTitle = newTitle == null ? "" : newTitle.trim();
		if (cleanTitle.isEmpty() || cleanTitle.length() > MAX_TITLE_LENGTH)
		{
			throw new IllegalArgumentException("Use a goal title of 1–80 characters.");
		}
		List<Step> updated = new ArrayList<>();
		boolean[] used = new boolean[steps.size()];
		for (String line : (lines == null ? "" : lines).split("\\R"))
		{
			String text = line.trim();
			if (text.isEmpty())
			{
				continue;
			}
			if (text.length() > ReminderState.MAX_LENGTH || updated.size() == MAX_STEPS)
			{
				throw new IllegalArgumentException("Use up to 20 steps, each up to 240 characters.");
			}
			boolean done = false;
			String id = null;
			for (int i = 0; i < steps.size(); i++)
			{
				if (!used[i] && steps.get(i).text.equals(text))
				{
					done = steps.get(i).done;
					id = steps.get(i).id;
					used[i] = true;
					break;
				}
			}
			Step item = new Step(text, done);
			if (id != null) { item.id = id; }
			updated.add(item);
		}
		if (updated.isEmpty())
		{
			throw new IllegalArgumentException("Add at least one step, with one step per line.");
		}
		title = cleanTitle;
		steps = updated;
		remindOnLogin = login;
	}

	void setDone(int index, boolean done)
	{
		if (index >= 0 && index < steps.size())
		{
			steps.get(index).done = done;
		}
	}

	void restore()
	{
		if (title == null || title.trim().isEmpty() || title.length() > MAX_TITLE_LENGTH
			|| steps == null || steps.isEmpty() || steps.size() > MAX_STEPS)
		{
			clear();
			return;
		}
		java.util.Set<String> ids = new java.util.HashSet<>();
		for (Step step : steps)
		{
			if (step == null || step.text == null || step.text.trim().isEmpty() || step.text.length() > ReminderState.MAX_LENGTH)
			{
				clear();
				return;
			}
			if (step.id == null || step.id.isEmpty() || !ids.add(step.id))
			{
				step.id = java.util.UUID.randomUUID().toString();
				ids.add(step.id);
			}
		}
	}

	void clear()
	{
		title = "";
		steps = new ArrayList<>();
		remindOnLogin = true;
	}
}
