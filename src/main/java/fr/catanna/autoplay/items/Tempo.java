package fr.catanna.autoplay.items;

import java.util.ArrayDeque;
import java.util.Deque;

public final class Tempo {
    public static final double NEVER = -1;
    private static final double OPENING = 0.12;

    private final Deque<Frame> frames = new ArrayDeque<>();
    private double seconds;
    private double contact = NEVER;
    private double leap = NEVER;

    private static final class Frame {
        private final boolean parallel;
        private final double start;
        private final double leap;
        private final double contact;
        private Object branch;
        private double longest;

        private Frame(boolean parallel, double start, double leap, double contact) {
            this.parallel = parallel;
            this.start = start;
            this.leap = leap;
            this.contact = contact;
            longest = start;
        }
    }

    public void enter(boolean parallel, double window) {
        frames.push(new Frame(parallel, seconds, leap, contact));
        if (window > 0) {
            contact = seconds - window + Math.min(window, OPENING);
        }
    }

    public void leave() {
        Frame frame = frames.poll();
        if (frame != null) {
            seconds = Math.max(seconds, frame.longest);
            contact = frame.contact;
        }
    }

    public void branch(Object tag) {
        Frame frame = frames.peek();
        if (frame == null || !frame.parallel || tag.equals(frame.branch)) {
            return;
        }
        frame.branch = tag;
        frame.longest = Math.max(frame.longest, seconds);
        seconds = frame.start;
        leap = frame.leap;
    }

    public void pass(double duration) {
        seconds += duration;
    }

    public void leap() {
        leap = seconds;
    }

    public void land() {
        leap = NEVER;
    }

    public double seconds() {
        return seconds;
    }

    public double blow() {
        return contact == NEVER ? seconds : contact;
    }

    public double leapt() {
        return leap;
    }
}
