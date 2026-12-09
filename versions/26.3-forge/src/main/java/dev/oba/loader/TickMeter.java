// tick 耗时的接收方。
//
// Watchdog 只负责在 tick 开始/结束时叫一声，具体怎么统计交给实现方
// （现在是 dev.oba.prof.LagProfiler）。这样看门狗不用知道采样器存在。
package dev.oba.loader;

public interface TickMeter {

    TickMeter NONE = new TickMeter() {
    };

    // 一次 tick 开始，记时间戳
    default void tickStart() {
    }

    // 一次 tick 结束，把这一段算进统计
    default void tickEnd() {
    }
}
