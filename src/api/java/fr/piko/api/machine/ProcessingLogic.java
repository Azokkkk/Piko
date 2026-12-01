package fr.piko.api.machine;

/** Avancement d'une operation de machine, independant du monde (testable). */
public final class ProcessingLogic {
    public record TickResult(int energyUsed, boolean completed) {
        static final TickResult IDLE = new TickResult(0, false);
    }

    private int progress;

    public TickResult tick(int energyAvailable, int energyPerTick, int ticksRequired, boolean canProcess) {
        if (!canProcess) {
            progress = 0;
            return TickResult.IDLE;
        }
        if (energyAvailable < energyPerTick) {
            return TickResult.IDLE;
        }
        progress++;
        if (progress >= ticksRequired) {
            progress = 0;
            return new TickResult(energyPerTick, true);
        }
        return new TickResult(energyPerTick, false);
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = Math.max(0, progress);
    }
}
