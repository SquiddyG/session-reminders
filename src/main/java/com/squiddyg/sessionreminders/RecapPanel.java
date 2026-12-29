package com.squiddyg.sessionreminders;

import java.awt.BorderLayout;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import net.runelite.client.ui.ColorScheme;

final class RecapPanel extends JPanel
{
	private final JTextArea recap = new JTextArea();
	private final JButton toggle = new JButton("Show recap");
	private String profile;

	RecapPanel(Consumer<String> onToggle)
	{
		super(new BorderLayout(0, 12));
		setBorder(BorderFactory.createEmptyBorder(12, 8, 12, 8));
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		recap.setEditable(false);
		recap.setFocusable(false);
		recap.setLineWrap(true);
		recap.setWrapStyleWord(true);
		recap.setBackground(ColorScheme.DARK_GRAY_COLOR);
		add(recap, BorderLayout.CENTER);
		add(toggle, BorderLayout.SOUTH);
		toggle.addActionListener(e -> onToggle.accept(profile));
		showState(null, null, false);
	}

	void showState(String profile, String text, boolean visible)
	{
		this.profile = profile;
		recap.setText(profile == null ? "Log in to view your last session."
			: text == null ? "No previous session recorded yet. Play with Session Reminders enabled, then log out and back in to see your recap."
			: text);
		toggle.setEnabled(profile != null && text != null);
		toggle.setText(visible ? "Dismiss recap" : "Show recap");
	}
}
