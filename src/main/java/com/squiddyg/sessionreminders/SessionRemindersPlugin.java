package com.squiddyg.sessionreminders;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Objects;
import java.util.Map;
import java.util.LinkedHashMap;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.overlay.OverlayManager;

@PluginDescriptor(
	name = "Session Reminders",
	description = "Saved goal checklists, login reminders, last-session recaps and next-bank messages",
	tags = {"bank", "reminder", "message", "note", "goal", "login", "checklist", "recap", "xp"}
)
public class SessionRemindersPlugin extends Plugin
{
	// Keep the original storage namespace so the rename preserves saved account data.
	private static final String GROUP = "nextbankreminder";
	private static final String KEY = "reminder";
	private static final String GOAL_KEY = "goal";
	private static final String RECAP_KEY = "sessionRecap";
	private static final String LOGIN_NOTE_KEY = "loginNote";
	@Inject private Client client;
	@Inject private ClientThread clientThread;
	@Inject private ConfigManager configManager;
	@Inject private ClientToolbar toolbar;
	@Inject private OverlayManager overlayManager;
	@Inject private Gson gson;

	private MessageReminderPanel panel;
	private NavigationButton navigation;
	private SessionRemindersOverlay overlay;
	private ReminderState state = new ReminderState();
	private GoalState goal = new GoalState();
	private GoalPanel goalPanel;
	private GoalPanel.Actions goalActions;
	private long goalRevision;
	private boolean goalVisible;
	private LoginReminderGate loginGate;
	private String activeProfile;
	private volatile String dueMessage;
	private volatile String goalMessage;
	private volatile boolean running;
	private Object session;
	private SessionTracker tracker;
	private RecapPanel recapPanel;
	private boolean recapVisible;
	private volatile String recapMessage;
	private boolean questsDirty = true;
	private ReminderState loginNote = new ReminderState();
	private MessageReminderPanel loginNotePanel;
	private volatile String loginNoteMessage;
	private boolean noteQueuedThisSession;

	@Override
	protected void startUp() throws Exception
	{
		running = true;
		noteQueuedThisSession = false;
		questsDirty = true;
		tracker = new SessionTracker(new SessionTracker.Storage()
		{
			public SessionTracker.History load(String profile)
			{
				String saved = configManager.getConfiguration(GROUP, profile, RECAP_KEY);
				try
				{
					return saved == null ? null : gson.fromJson(saved, SessionTracker.History.class);
				}
				catch (JsonParseException | IllegalStateException ignored)
				{
					return null;
				}
			}
			public void save(String profile, SessionTracker.History history)
			{
				configManager.setConfiguration(GROUP, profile, RECAP_KEY, gson.toJson(history));
			}
		});
		loginGate = new LoginReminderGate(client.getGameState() == GameState.LOGIN_SCREEN
			|| client.getGameState() == GameState.LOGGING_IN);
		session = new Object();
		Object currentSession = session;
		Runnable init = () ->
		{
			panel = new MessageReminderPanel(
				(profile, message) -> clientThread.invokeLater(() -> queue(currentSession, profile, message)),
				profile -> clientThread.invokeLater(() -> clear(currentSession, profile)));
			loginNotePanel = new MessageReminderPanel(
				(profile, message) -> clientThread.invokeLater(() -> queueLoginNote(currentSession, profile, message)),
				profile -> clientThread.invokeLater(() ->
				{
					if (canEdit(currentSession, profile))
					{
						loginNote.clear();
						persistLoginNote();
						publish();
					}
				}), true);
			goalActions = new GoalPanel.Actions()
			{
				public void save(String profile, String title, String steps, boolean remind)
				{
					clientThread.invokeLater(() -> saveGoal(currentSession, profile, title, steps, remind));
				}
				public void tick(String profile, long revision, int index, boolean done)
				{
					clientThread.invokeLater(() -> tickGoal(currentSession, profile, revision, index, done));
				}
				public void clear(String profile)
				{
					clientThread.invokeLater(() ->
					{
						if (canEdit(currentSession, profile))
						{
							goal.clear();
							goalRevision++;
							goalVisible = false;
							persistGoal();
							publish();
						}
					});
				}
				public void toggleReminder(String profile)
				{
					clientThread.invokeLater(() ->
					{
						if (canEdit(currentSession, profile))
						{
							goalVisible = !goalVisible && goal.currentIndex() >= 0;
							publish();
						}
					});
				}
			};
			goalPanel = new GoalPanel(goalActions);
			recapPanel = new RecapPanel(profile -> clientThread.invokeLater(() ->
			{
				if (canEdit(currentSession, profile))
				{
					recapVisible = !recapVisible && tracker.previous(profile, 3) != null;
					publish();
				}
			}));
			JTabbedPane tabs = new JTabbedPane();
			tabs.addTab("Goals", goalPanel);
			tabs.addTab("Bank", panel);
			tabs.addTab("Login", loginNotePanel);
			tabs.addTab("Recap", recapPanel);
			PluginPanel root = new PluginPanel() {};
			root.setLayout(new BorderLayout());
			root.add(tabs, BorderLayout.NORTH);
			navigation = NavigationButton.builder().tooltip("Session Reminders")
				.icon(createIcon()).priority(8).panel(root).build();
			toolbar.addNavigation(navigation);
		};
		if (SwingUtilities.isEventDispatchThread())
		{
			init.run();
		}
		else
		{
			SwingUtilities.invokeAndWait(init);
		}
		overlay = new SessionRemindersOverlay(this);
		overlayManager.add(overlay);
		clientThread.invokeLater(() ->
		{
			if (running && session == currentSession)
			{
				syncProfile(false);
			}
		});
	}

	@Override
	protected void shutDown()
	{
		running = false;
		tracker.close();
		recapMessage = null;
		recapVisible = false;
		dueMessage = null;
		loginNoteMessage = null;
		loginNote = new ReminderState();
		goalMessage = null;
		activeProfile = null;
		state = new ReminderState();
		goal = new GoalState();
		goalVisible = false;
		goalRevision++;
		if (overlay != null)
		{
			overlayManager.remove(overlay);
		}
		if (navigation != null)
		{
			toolbar.removeNavigation(navigation);
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (!running || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		syncProfile(false);
		boolean recapStarted = sampleRecap();
		if ((recapStarted || questsDirty) && tracker.isTracking(activeProfile))
		{
			Map<String, Boolean> quests = QuestSnapshot.read(client);
			if (quests != null)
			{
				tracker.sampleQuests(activeProfile, quests);
				questsDirty = false;
			}
		}
		if (loginGate.consume(true, activeProfile != null && tracker.isTracking(activeProfile)))
		{
			if (!noteQueuedThisSession && loginNote.observeLogin()) { persistLoginNote(); }
			goalVisible = goal.isRemindOnLogin() && goal.currentIndex() >= 0;
			recapVisible = tracker.previous(activeProfile, 3) != null;
			publish();
		}
		else if (recapStarted)
		{
			publish();
		}
		if (activeProfile != null && state.observeBank(isBankOpen()))
		{
			save();
			publish();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() != GameState.LOGGED_IN) { questsDirty = true; }
		if (running && event.getGameState() == GameState.LOGIN_SCREEN)
		{
			noteQueuedThisSession = false;
			tracker.finish();
			loginGate.onLoginScreen();
		}
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.LOGGING_IN)
		{
			resetView();
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		// Coalesce all quest-related variable changes into one scan per game tick.
		questsDirty = true;
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		clientThread.invokeLater(() -> syncProfile(true));
	}

	@Subscribe
	public void onProfileChanged(ProfileChanged event)
	{
		clientThread.invokeLater(() -> syncProfile(true));
	}

	private void syncProfile(boolean reload)
	{
		if (!running)
		{
			return;
		}
		String profile = client.getGameState() == GameState.LOGGED_IN ? configManager.getRSProfileKey() : null;
		if (!reload && Objects.equals(activeProfile, profile))
		{
			return;
		}
		boolean accountChanged = !Objects.equals(activeProfile, profile);
		activeProfile = profile;
		state = new ReminderState();
		loginNote = new ReminderState();
		goal = new GoalState();
		goalRevision++;
		if (accountChanged)
		{
			goalVisible = false;
			recapVisible = false;
		}
		if (profile != null)
		{
			String saved = configManager.getConfiguration(GROUP, profile, KEY);
			if (saved != null)
			{
				try
				{
					ReminderState restored = gson.fromJson(saved, ReminderState.class);
					if (restored != null)
					{
						state = restored;
					}
				}
				catch (JsonParseException | IllegalStateException ignored)
				{
					// A damaged saved reminder must not stop the panel from working.
				}
			}
			state.restore(isBankOpen());
			String savedLoginNote = configManager.getConfiguration(GROUP, profile, LOGIN_NOTE_KEY);
			if (savedLoginNote != null)
			{
				try
				{
					ReminderState restored = gson.fromJson(savedLoginNote, ReminderState.class);
					if (restored != null) { loginNote = restored; }
				}
				catch (JsonParseException | IllegalStateException ignored)
				{
					// Ignore a damaged note without affecting goals or bank reminders.
				}
			}
			loginNote.restore(false);
			String savedGoal = configManager.getConfiguration(GROUP, profile, GOAL_KEY);
			if (savedGoal != null)
			{
				try
				{
					GoalState restored = gson.fromJson(savedGoal, GoalState.class);
					if (restored != null)
					{
						goal = restored;
					}
				}
				catch (JsonParseException | IllegalStateException ignored)
				{
					// Keep the bank reminder usable if the saved checklist is damaged.
				}
			}
			goal.restore();
			// Persist IDs assigned to pre-recap checklist steps during migration.
			if (goal.hasGoal()) { persistGoal(); }
		}
		publish();
	}

	private boolean canEdit(Object currentSession, String profile)
	{
		if (!running || session != currentSession)
		{
			return false;
		}
		syncProfile(false);
		return profile != null && profile.equals(activeProfile);
	}

	private void queue(Object currentSession, String profile, String message)
	{
		if (!canEdit(currentSession, profile))
		{
			return;
		}
		try
		{
			state.queue(message, isBankOpen());
		}
		catch (IllegalArgumentException ignored)
		{
			return;
		}
		save();
		publish();
	}

	private void clear(Object currentSession, String profile)
	{
		if (canEdit(currentSession, profile))
		{
			state.clear();
			save();
			publish();
		}
	}

	private void save()
	{
		if (state.isPending())
		{
			configManager.setConfiguration(GROUP, activeProfile, KEY, gson.toJson(state));
		}
		else
		{
			configManager.unsetConfiguration(GROUP, activeProfile, KEY);
		}
	}

	private void resetView()
	{
		activeProfile = null;
		state = new ReminderState();
		loginNote = new ReminderState();
		goal = new GoalState();
		goalVisible = false;
		recapVisible = false;
		goalRevision++;
		publish();
	}

	private void queueLoginNote(Object currentSession, String profile, String message)
	{
		if (!canEdit(currentSession, profile)) { return; }
		try
		{
			loginNote.queue(message, false);
		}
		catch (IllegalArgumentException ignored)
		{
			return;
		}
		// A note written just after login must still wait for the following login.
		noteQueuedThisSession = true;
		persistLoginNote();
		publish();
	}

	private void persistLoginNote()
	{
		if (loginNote.isPending())
		{
			configManager.setConfiguration(GROUP, activeProfile, LOGIN_NOTE_KEY, gson.toJson(loginNote));
		}
		else
		{
			configManager.unsetConfiguration(GROUP, activeProfile, LOGIN_NOTE_KEY);
		}
	}

	private void saveGoal(Object currentSession, String profile, String title, String steps, boolean remind)
	{
		if (!canEdit(currentSession, profile))
		{
			return;
		}
		try
		{
			goal.update(title, steps, remind);
		}
		catch (IllegalArgumentException ignored)
		{
			return;
		}
		goalRevision++;
		goalVisible = goal.currentIndex() >= 0;
		persistGoal();
		publish();
	}

	private void tickGoal(Object currentSession, String profile, long revision, int index, boolean done)
	{
		if (canEdit(currentSession, profile) && revision == goalRevision)
		{
			if (index < 0 || index >= goal.getSteps().size()) { return; }
			sampleRecap();
			tracker.tickStep(profile, goal.stepId(index), goal.getSteps().get(index).getText(), done);
			goal.setDone(index, done);
			if (goal.currentIndex() < 0)
			{
				goalVisible = false;
			}
			persistGoal();
			publish();
		}
	}

	private void persistGoal()
	{
		if (goal.hasGoal())
		{
			configManager.setConfiguration(GROUP, activeProfile, GOAL_KEY, gson.toJson(goal));
		}
		else
		{
			configManager.unsetConfiguration(GROUP, activeProfile, GOAL_KEY);
		}
	}

	private void publish()
	{
		String profile = activeProfile;
		String message = state.getMessage();
		boolean due = state.isDue();
		dueMessage = profile != null && due ? message : null;
		String noteText = loginNote.getMessage();
		boolean noteDue = loginNote.isDue();
		loginNoteMessage = profile != null && noteDue ? "Next login note\n" + noteText : null;
		MessageReminderPanel noteTarget = loginNotePanel;
		goalMessage = profile != null && goalVisible ? goal.reminder() : null;
		recapMessage = profile != null && recapVisible ? tracker.previous(profile, 3) : null;
		String recapText = tracker.previous(profile, Integer.MAX_VALUE);
		RecapPanel recapTarget = recapPanel;
		boolean recapShown = recapVisible;
		GoalState snapshot = goal.copy();
		GoalPanel goalTarget = goalPanel;
		GoalPanel.Actions actions = goalActions;
		long revision = goalRevision;
		boolean visible = goalVisible;
		MessageReminderPanel target = panel;
		Object currentSession = session;
		SwingUtilities.invokeLater(() ->
		{
			if (running && session == currentSession && target != null)
			{
				target.showState(profile, message, due);
				if (noteTarget != null) { noteTarget.showState(profile, noteText, noteDue); }
				if (goalTarget != null)
				{
					goalTarget.showState(profile, snapshot, visible, revision, actions);
				}
				if (recapTarget != null) { recapTarget.showState(profile, recapText, recapShown); }
			}
		});
	}

	private boolean isBankOpen()
	{
		Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		return bank != null && !bank.isHidden();
	}

	private boolean sampleRecap()
	{
		if (!running || activeProfile == null || client.getGameState() != GameState.LOGGED_IN) { return false; }
		Map<String, SessionTracker.SkillSnapshot> stats = new LinkedHashMap<>();
		for (Skill skill : Skill.values())
		{
			if (skill == Skill.OVERALL) { continue; }
			int xp = client.getSkillExperience(skill);
			int level = client.getRealSkillLevel(skill);
			// Wait for loaded skill data; never use a zeroed login snapshot as a baseline.
			if (xp < 0 || level < 1) { return false; }
			stats.put(skill.getName(), new SessionTracker.SkillSnapshot(xp, level));
		}
		return tracker.sample(activeProfile, stats, goal.completedIds());
	}

	String getDueMessage()
	{
		if (!running || client.getGameState() != GameState.LOGGED_IN) { return null; }
		if (dueMessage != null) { return dueMessage; }
		if (loginNoteMessage != null) { return loginNoteMessage; }
		return recapMessage != null ? recapMessage : goalMessage;
	}

	private static BufferedImage createIcon()
	{
		BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(ColorScheme.BRAND_ORANGE);
		graphics.setStroke(new BasicStroke(1.5f));
		graphics.drawRoundRect(1, 3, 13, 10, 2, 2);
		graphics.drawLine(2, 4, 8, 9);
		graphics.drawLine(8, 9, 14, 4);
		graphics.dispose();
		return image;
	}
}
