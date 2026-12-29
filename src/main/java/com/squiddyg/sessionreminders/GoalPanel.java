package com.squiddyg.sessionreminders;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.ui.ColorScheme;

final class GoalPanel extends JPanel
{
	interface Actions
	{
		void save(String profile, String title, String steps, boolean remindOnLogin);
		void tick(String profile, long revision, int index, boolean done);
		void clear(String profile);
		void toggleReminder(String profile);
	}

	private final JTextField title = new JTextField();
	private final JTextArea steps = new JTextArea(5, 16);
	private final JCheckBox login = new JCheckBox("Remind me on login", true);
	private final JButton save = new JButton("Save goal");
	private final JButton clear = new JButton("Clear goal");
	private final JButton reminder = new JButton("Show current step");
	private final JLabel status = new JLabel("Log in to set a goal.");
	private final JTextArea error = new JTextArea();
	private final JPanel checklist = new JPanel();
	private String profile;
	private String savedTitle = "";
	private String savedLines = "";
	private boolean savedLogin = true;

	GoalPanel(Actions actions)
	{
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		setBorder(BorderFactory.createEmptyBorder(12, 8, 12, 8));
		add(new JLabel("Goal"));
		title.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		title.setToolTipText("For example: Get the drop");
		add(title);
		add(Box.createVerticalStrut(8));
		add(new JLabel("Steps — one per line"));
		steps.setLineWrap(true);
		steps.setWrapStyleWord(true);
		JScrollPane scroll = new JScrollPane(steps);
		scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 125));
		add(scroll);
		add(login);
		add(save);
		error.setEditable(false);
		error.setFocusable(false);
		error.setLineWrap(true);
		error.setWrapStyleWord(true);
		error.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
		error.setBackground(ColorScheme.DARK_GRAY_COLOR);
		error.setVisible(false);
		add(error);
		add(Box.createVerticalStrut(12));
		add(status);
		checklist.setLayout(new BoxLayout(checklist, BoxLayout.Y_AXIS));
		checklist.setBackground(ColorScheme.DARK_GRAY_COLOR);
		add(checklist);
		add(Box.createVerticalStrut(8));
		add(reminder);
		add(Box.createVerticalStrut(8));
		add(clear);
		for (Component child : getComponents())
		{
			if (child instanceof javax.swing.JComponent)
			{
				((javax.swing.JComponent) child).setAlignmentX(Component.LEFT_ALIGNMENT);
			}
		}
		DocumentListener validate = new DocumentListener()
		{
			public void insertUpdate(DocumentEvent e) { updateSave(); }
			public void removeUpdate(DocumentEvent e) { updateSave(); }
			public void changedUpdate(DocumentEvent e) { updateSave(); }
		};
		title.getDocument().addDocumentListener(validate);
		steps.getDocument().addDocumentListener(validate);
		save.addActionListener(e -> actions.save(profile, title.getText(), steps.getText(), login.isSelected()));
		clear.addActionListener(e -> actions.clear(profile));
		reminder.addActionListener(e -> actions.toggleReminder(profile));
		showState(null, new GoalState(), false, 0, actions);
	}

	void showState(String profile, GoalState goal, boolean visible, long revision, Actions actions)
	{
		List<String> texts = new ArrayList<>();
		for (GoalState.Step step : goal.getSteps())
		{
			texts.add(step.getText());
		}
		String lines = String.join("\n", texts);
		boolean accountChanged = !Objects.equals(this.profile, profile);
		if (accountChanged || !savedTitle.equals(goal.getTitle()) || !savedLines.equals(lines) || savedLogin != goal.isRemindOnLogin())
		{
			title.setText(goal.getTitle());
			steps.setText(lines);
			login.setSelected(goal.isRemindOnLogin());
		}
		this.profile = profile;
		savedTitle = goal.getTitle();
		savedLines = lines;
		savedLogin = goal.isRemindOnLogin();
		title.setEnabled(profile != null);
		steps.setEnabled(profile != null);
		login.setEnabled(profile != null);
		clear.setEnabled(profile != null && goal.hasGoal());
		reminder.setEnabled(profile != null && goal.currentIndex() >= 0);
		reminder.setText(visible ? "Dismiss for this session" : "Show current step");
		status.setText(profile == null ? "Log in to set a goal." : !goal.hasGoal() ? "No goal saved."
			: goal.currentIndex() < 0 ? "Goal complete!" : "Current: step " + (goal.currentIndex() + 1) + " of " + texts.size());
		checklist.removeAll();
		for (int i = 0; i < goal.getSteps().size(); i++)
		{
			GoalState.Step step = goal.getSteps().get(i);
			JPanel row = new JPanel(new BorderLayout(4, 0));
			JCheckBox tick = new JCheckBox();
			tick.setSelected(step.isDone());
			tick.setToolTipText("Mark step " + (i + 1) + " complete");
			JTextArea text = new JTextArea((i + 1) + ". " + step.getText());
			text.setEditable(false);
			text.setFocusable(false);
			text.setLineWrap(true);
			text.setWrapStyleWord(true);
			text.setBackground(ColorScheme.DARK_GRAY_COLOR);
			text.setForeground(step.isDone() ? java.awt.Color.GRAY : java.awt.Color.WHITE);
			row.add(tick, BorderLayout.WEST);
			row.add(text, BorderLayout.CENTER);
			int index = i;
			tick.addActionListener(e -> actions.tick(profile, revision, index, tick.isSelected()));
			checklist.add(row);
		}
		updateSave();
		revalidate();
		repaint();
	}

	private void updateSave()
	{
		String validation = "";
		try
		{
			new GoalState().update(title.getText(), steps.getText(), login.isSelected());
		}
		catch (IllegalArgumentException ex)
		{
			validation = ex.getMessage();
		}
		save.setEnabled(profile != null && validation.isEmpty());
		boolean hasDraft = !title.getText().isEmpty() || !steps.getText().isEmpty();
		error.setText(validation);
		error.setVisible(profile != null && hasDraft && !validation.isEmpty());
	}
}
