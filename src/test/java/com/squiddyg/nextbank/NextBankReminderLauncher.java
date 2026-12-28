package com.squiddyg.nextbank;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class NextBankReminderLauncher
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(NextBankReminderPlugin.class);
		RuneLite.main(args);
	}
}
