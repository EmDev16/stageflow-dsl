package org.example.stageflowdsl.model;

/**
 * Where an actor is and what they look like at one moment in time. The canvas draws these.
 *
 * @param facing  direction the actor faces, in radians (PI/2 = towards the audience)
 * @param emotion current emotion word, or null
 */
public record ActorState(String name, Point position, double facing, boolean sitting, String emotion) { }
