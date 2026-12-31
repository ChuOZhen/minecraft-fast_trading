package com.xsdc.fasttrading.network;

/**
 * Result of a refresh request, sent from the server so that the client never
 * has to guess whether a librarian is eligible.
 */
public enum RefreshStatus {
	IDLE,
	ACTIVE,
	FOUND,
	STOPPED,
	NO_PERMISSION,
	NOT_LIBRARIAN,
	LOCKED_TRADED,
	INVALID_TARGET,
	INVALID_PRICE,
	MENU_UNAVAILABLE,
	ERROR
}
