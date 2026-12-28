package com.squiddyg.nextbank;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Objects;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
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
import net.runelite.client.ui.overlay.OverlayManager;

@PluginDescriptor(
	name = "Next Bank Reminder",
	description = "Shows your custom reminder the next time you open your bank",
	tags = {"bank", "reminder", "message", "note"}
)
public class NextBankReminderPlugin extends Plugin
{
	private static final String GROUP = "nextbankreminder";
	private static final String KEY = "reminder";
	@Inject private Client client;
	@Inject private ClientThread clientThread;
	@Inject private ConfigManager configManager;
	@Inject private ClientToolbar toolbar;
	@Inject private OverlayManager overlayManager;
	@Inject private Gson gson;

	private NextBankReminderPanel panel;
	private NavigationButton navigation;
	private NextBankReminderOverlay overlay;
	private ReminderState state = new ReminderState();
	private String activeProfile;
	private volatile String dueMessage;
	private volatile boolean running;
	private Object session;

	@Override
	protected void startUp() throws Exception
	{
		running = true;
		session = new Object();
		Object currentSession = session;
		Runnable init = () ->
		{
			panel = new NextBankReminderPanel(
				(profile, message) -> clientThread.invokeLater(() -> queue(currentSession, profile, message)),
				profile -> clientThread.invokeLater(() -> clear(currentSession, profile)));
			navigation = NavigationButton.builder().tooltip("Next Bank Reminder")
				.icon(createIcon()).priority(8).panel(panel).build();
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
		overlay = new NextBankReminderOverlay(this);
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
		dueMessage = null;
		activeProfile = null;
		state = new ReminderState();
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
		if (activeProfile != null && state.observeBank(isBankOpen()))
		{
			save();
			publish();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.LOGGING_IN)
		{
			resetView();
		}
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
		activeProfile = profile;
		state = new ReminderState();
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
		publish();
	}

	private void publish()
	{
		String profile = activeProfile;
		String message = state.getMessage();
		boolean due = state.isDue();
		dueMessage = profile != null && due ? message : null;
		NextBankReminderPanel target = panel;
		Object currentSession = session;
		SwingUtilities.invokeLater(() ->
		{
			if (running && session == currentSession && target != null)
			{
				target.showState(profile, message, due);
			}
		});
	}

	private boolean isBankOpen()
	{
		Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		return bank != null && !bank.isHidden();
	}

	String getDueMessage()
	{
		return running && client.getGameState() == GameState.LOGGED_IN ? dueMessage : null;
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
