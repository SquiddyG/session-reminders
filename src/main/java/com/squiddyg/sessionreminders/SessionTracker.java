package com.squiddyg.sessionreminders;

import java.text.NumberFormat;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;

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
		private Map<String, String> completedNames = new LinkedHashMap<>();
		private Set<String> completedQuests = new LinkedHashSet<>();
		private boolean questsTracked;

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
			// v0.3.0 saved counts/IDs only; keep those totals without inventing names.
			if (completedNames == null) { completedNames = new LinkedHashMap<>(); }
			completedNames.entrySet().removeIf(entry -> entry.getKey() == null || !completed.contains(entry.getKey())
				|| entry.getValue() == null || entry.getValue().trim().isEmpty() || entry.getValue().length() > ReminderState.MAX_LENGTH);
			if (completedQuests == null) { completedQuests = new LinkedHashSet<>(); }
			completedQuests.removeIf(name -> name == null || name.trim().isEmpty() || name.length() > 240);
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
				.append(levels).append(levels == 1 ? " level gained" : " levels gained");
			if (questsTracked)
			{
				text.append("\nQuest log completions (automatic): ").append(completedQuests.size());
				int shownQuests = 0;
				for (String name : completedQuests)
				{
					if (shownQuests++ == skillLimit)
					{
						text.append("\nMore quests in the Recap tab.");
						break;
					}
					text.append("\n✓ ").append(name);
				}
			}
			else
			{
				text.append("\nAutomatic quest tracking was unavailable for this recap.");
			}
			text.append('\n').append(completed.size())
				.append(completed.size() == 1 ? " checklist step completed (manual)" : " checklist steps completed (manual)");
			int namedSteps = 0;
			for (String name : completedNames.values())
			{
				if (namedSteps++ == skillLimit)
				{
					text.append("\nMore completed steps in the Recap tab.");
					break;
				}
				String display = skillLimit == Integer.MAX_VALUE || name.length() <= 80 ? name : name.substring(0, 77) + "...";
				text.append("\n✓ ").append(display.replaceAll("\\R", " "));
			}
			int unnamed = completed.size() - completedNames.size();
			if (unnamed > 0)
			{
				text.append('\n').append(unnamed).append(" earlier step name(s) were not recorded.");
			}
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
	private final Map<String, Boolean> questBaseline = new LinkedHashMap<>();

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
			questBaseline.clear();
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

	/** Record only observed unfinished-to-finished transitions, never login history. */
	synchronized void sampleQuests(String account, Map<String, Boolean> states)
	{
		if (!isTracking(account) || states == null || states.isEmpty()) { return; }
		boolean changed = !history.current.questsTracked;
		history.current.questsTracked = true;
		for (Map.Entry<String, Boolean> entry : states.entrySet())
		{
			if (entry.getKey() == null || entry.getValue() == null) { continue; }
			Boolean before = questBaseline.get(entry.getKey());
			if (before == null || entry.getValue())
			{
				// Finished quests stay finished even if a reconnect briefly resets vars.
				questBaseline.put(entry.getKey(), entry.getValue());
			}
			if (Boolean.FALSE.equals(before) && entry.getValue())
			{
				changed |= history.current.completedQuests.add(entry.getKey());
			}
		}
		if (changed) { storage.save(profile, history); }
	}

	synchronized void tickStep(String account, String stepId, String stepName, boolean done)
	{
		if (stopped || !java.util.Objects.equals(account, profile) || history.current == null || stepId == null) { return; }
		boolean changed;
		if (done && !history.current.initiallyDone.contains(stepId))
		{
			changed = history.current.completed.add(stepId);
			if (stepName != null && !stepName.trim().isEmpty() && stepName.length() <= ReminderState.MAX_LENGTH)
			{
				String old = history.current.completedNames.put(stepId, stepName);
				changed |= !java.util.Objects.equals(old, stepName);
			}
		}
		else
		{
			changed = history.current.completed.remove(stepId);
			changed |= history.current.completedNames.remove(stepId) != null;
		}
		if (changed) { storage.save(profile, history); }
	}

	synchronized void finish()
	{
		if (profile != null && history.current != null)
		{
			history.previous = history.current;
			history.current = null;
			questBaseline.clear();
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
