// 造 TickHook 的工厂。三个参数分别是「tick 开始」「tick 结束」「停服」。
//
// 单独定义一个接口，是因为要三个回调，java.util.function 里没有现成的三参类型，
// 硬塞进 BiFunction 只会让适配层再包一层 lambda。
package dev.oba.loader;

@FunctionalInterface
public interface TickHookFactory {

    TickHook create(Runnable onStart, Runnable onTick, Runnable onStopping);
}
