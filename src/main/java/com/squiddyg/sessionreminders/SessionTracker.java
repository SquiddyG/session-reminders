package com.squiddyg.sessionreminders;

import java.text.NumberFormat;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Checkpoints the current session and retains one previous session per account. */
final class SessionTracker
{
	interface Storage
	{
		History load(String profile);
		void save(String profile, History history);
	}

	static final class SkillSnapshot
	{
		private int xp;
		private int level;

		SkillSnapshot(int xp, int level)
		{
			this.xp = xp;
			this.level = level;
		}
	}

	static final class Progress
	{
		private int startXp;
		private int startLevel;
		private int xp;
		private int level;

		Progress(SkillSnapshot skill)
		{
			startXp = xp = skill.xp;
			startLevel = level = skill.level;
		}
	}

	static final class Recap
	{
		private Map<String, Progress> skills = new LinkedHashMap<>();
		private Set<String> initiallyDone = new HashSet<>();
		private Set<String> completed = new HashSet<>();

		boolean valid()
		{
			if (skills == null || skills.size() > 64 || initiallyDone == null || completed == null)
			{
				return false;
			}
			for (Map.Entry<String, Progress> entry : skills.entrySet())
			{
				Progress p = entry.getValue();
				if (entry.getKey() == null || p == null || p.startXp < 0 || p.xp < 0
					|| p.startLevel < 1 || p.level < 1 || p.startLevel > 126 || p.level > 126)
				{
					return false;
				}
			}
			return true;
		}

		String describe(int skillLimit)
		{
			NumberFormat numbers = NumberFormat.getIntegerInstance(Locale.ENGLISH);
			long xp = 0;
			int levels = 0;
			for (Progress p : skills.values())
			{
				xp += Math.max(0, p.xp - p.startXp);
				levels += Math.max(0, p.level - p.startLevel);
			}
			StringBuilder text = new StringBuilder("Last session\n")
				.append(numbers.format(xp)).append(" XP gained\n")
				.append(levels).append(levels == 1 ? " level gained\n" : " levels gained\n")
				.append(completed.size()).append(completed.size() == 1 ? " checklist step completed" : " checklist steps completed");
			int shown = 0;
			for (Map.Entry<String, Progress> entry : skills.entrySet())
			{
				Progress p = entry.getValue();
				int gain = Math.max(0, p.xp - p.startXp);
				if (gain == 0 && p.level <= p.startLevel)
				{
					continue;
				}
				if (shown++ == skillLimit)
				{
					text.append("\nMore skills in the Recap tab.");
					break;
				}
				text.append('\n').append(entry.getKey()).append(": +").append(numbers.format(gain)).append(" XP");
				if (p.level > p.startLevel)
				{
					text.append(" (").append(p.startLevel).append(" → ").append(p.level).append(')');
				}
			}
			return text.toString();
		}
	}

	static final class History
	{
		private Recap previous;
		private Recap current;

		void restore()
		{
			if (previous != null && !previous.valid()) { previous = null; }
			if (current != null && !current.valid()) { current = null; }
		}
	}

	private final Storage storage;
	private String profile;
	private History history = new History();
	private boolean stopped;

	SessionTracker(Storage storage)
	{
		this.storage = storage;
	}

	/** Returns true when a new session begins, so the UI can refresh once. */
	synchronized boolean sample(String account, Map<String, SkillSnapshot> stats, Set<String> done)
	{
		if (stopped || account == null || stats.isEmpty()) { return false; }
		boolean starting = false;
		if (!account.equals(profile))
		{
			finish();
			profile = account;
			history = storage.load(account);
			if (history == null) { history = new History(); }
			history.restore();
			// A persisted current session came from an unclean exit or plugin restart.
			if (history.current != null)
			{
				history.previous = history.current;
				history.current = null;
			}
		}
		if (history.current == null)
		{
			history.current = new Recap();
			history.current.initiallyDone.addAll(done);
			starting = true;
		}
		boolean changed = starting;
		for (Map.Entry<String, SkillSnapshot> entry : stats.entrySet())
		{
			SkillSnapshot skill = entry.getValue();
			Progress progress = history.current.skills.get(entry.getKey());
			if (progress == null)
			{
				history.current.skills.put(entry.getKey(), new Progress(skill));
				changed = true;
			}
			else if (progress.xp != skill.xp || progress.level != skill.level)
			{
				progress.xp = skill.xp;
				progress.level = skill.level;
				changed = true;
			}
		}
		if (changed) { storage.save(profile, history); }
		return starting;
	}

	synchronized void tickStep(String account, String stepId, boolean done)
	{
		if (stopped || !java.util.Objects.equals(account, profile) || history.current == null || stepId == null) { return; }
		boolean changed;
		if (done && !history.current.initiallyDone.contains(stepId))
		{
			changed = history.current.completed.add(stepId);
		}
		else
		{
			changed = history.current.completed.remove(stepId);
		}
		if (changed) { storage.save(profile, history); }
	}

	synchronized void finish()
	{
		if (profile != null && history.current != null)
		{
			history.previous = history.current;
			history.current = null;
			storage.save(profile, history);
		}
	}

	synchronized String previous(String account, int skillLimit)
	{
		return java.util.Objects.equals(account, profile) && history.previous != null
			? history.previous.describe(skillLimit) : null;
	}

	synchronized boolean isTracking(String account)
	{
		return !stopped && java.util.Objects.equals(account, profile) && history.current != null;
	}

	synchronized void close()
	{
		stopped = true;
		finish();
	}
}
