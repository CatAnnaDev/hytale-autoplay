package fr.catanna.autoplay.combat;

final class Account {
    private final Combat weapons;
    private String told = "";

    Account(Combat weapons) {
        this.weapons = weapons;
    }

    void turn(Foe rival, String stage) {
        String next = stage + ">" + rival.name();
        if (!next.equals(told)) {
            told = next;
            weapons.note(next);
        }
    }

    void close() {
        told = "";
    }
}
