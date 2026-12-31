package com.radaeli.ruilib.ui.graph;

/**
 * Where the player asked for a new node.
 *
 * @param x       canvas position for its top left corner, or for the pin that takes the wire
 * @param pin     pin whose wire was dropped in the open, or null
 * @param wire    wire to put the node on, or null
 * @param screenX where to open a menu, in the units of the screen
 */
public record GraphPlace(int x, int y, PinRef pin, GraphWire wire, double screenX, double screenY) {
}
