package com.squiddyg.sessionreminders;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class SessionRemindersLauncher
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(SessionRemindersPlugin.class);
		RuneLite.main(args);
	}
}
