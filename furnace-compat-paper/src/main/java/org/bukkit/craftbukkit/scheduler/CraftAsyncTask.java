package org.bukkit.craftbukkit.scheduler;

import org.domi.furnace.compat.sched.LegacyTask;

/** 비동기 실행기에서 도는 작업의 손잡이(Paper 와 같은 이름·패키지 전용 — T-264). */
class CraftAsyncTask extends CraftTask {
    CraftAsyncTask(LegacyTask task) { super(task); }

    @Override
    boolean cancel0() { return super.cancel0(); }

    /** 지금 이 작업의 몸통을 돌리는 일꾼들(Paper 와 같은 LinkedList 사본). */
    public java.util.LinkedList<org.bukkit.scheduler.BukkitWorker> getWorkers() {
        java.util.LinkedList<org.bukkit.scheduler.BukkitWorker> out = new java.util.LinkedList<>();
        for (var w : org.domi.furnace.compat.paper.Compat.scheduler().activeWorkers()) {
            if (w.taskId() == task.taskId()) out.add(CraftTask.worker(w));
        }
        return out;
    }
}
