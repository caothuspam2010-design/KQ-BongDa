package com.kqbongda.live.model;

import java.io.Serializable;

public class LineupPlayer implements Serializable {
    private final String name;
    private final String jersey;
    private final String position;
    private final int formationPlace;
    private final boolean starter;
    private final boolean subbedIn;
    private final boolean subbedOut;

    public LineupPlayer(String name, String jersey, String position, int formationPlace,
                        boolean starter, boolean subbedIn, boolean subbedOut) {
        this.name = name != null ? name : "";
        this.jersey = jersey != null ? jersey : "";
        this.position = position != null ? position : "";
        this.formationPlace = formationPlace;
        this.starter = starter;
        this.subbedIn = subbedIn;
        this.subbedOut = subbedOut;
    }

    public String getName() { return name; }
    public String getJersey() { return jersey; }
    public String getPosition() { return position; }
    public int getFormationPlace() { return formationPlace; }
    public boolean isStarter() { return starter; }
    public boolean isSubbedIn() { return subbedIn; }
    public boolean isSubbedOut() { return subbedOut; }

    public String getShortLastName() {
        String trimmed = name.trim();
        if (trimmed.isEmpty()) return "";
        String[] parts = trimmed.split("\\s+");
        if (parts.length == 1) return trimmed;
        String last = parts[parts.length - 1];
        if (last.length() <= 2 && parts.length >= 2) {
            return parts[parts.length - 2] + " " + last;
        }
        return last;
    }
}
