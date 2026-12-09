# 让模组把错误交给 OBA（接口规范）

OBA 平时靠读日志猜。模组自己其实知道得更多：哪个子系统炸了、玩家在做什么、哪个依赖返回了 null。
这份接口就是让模组把这件事直接讲出来，不用等日志里出现一行看不懂的堆栈。

接口只有五个类，放在 `dev.oba.api` 包里，**不引入任何第三方依赖**，也不需要把 OBA 作为编译期依赖
（用反射或 `compileOnly` 都行；方法签名变了会以 `NoSuchMethodError` 报在调用处，不会拖垮别的模组）。

## 1. 一行就够

```java
dev.oba.api.ObaApi.note("mymod", "config file was missing, fell back to defaults");
```

`note` 是 `report(modId).note(标题).send()` 的简写。它只记录，不弹窗、不写盘，直到有人敲 `/oba api` 或
OBA 在退出时把这一场的东西打包。

## 2. 带现场的报告

```java
try {
    loadRecipes();
} catch (Throwable t) {
    dev.oba.api.ObaApi.failure("mymod", t, "loading recipes from data/mymod/recipes");
}
```

`failure(modId, throwable, context)` 会取异常链里的前几帧、按 `Caused by` 串起来，并把 `context` 作为
「当时在做什么」写进去。它**不抛出、不吞掉**：异常该往上抛你还得抛，OBA 只负责记一份。

想自己拼内容就用链式写法：

```java
dev.oba.api.ObaApi.report("mymod")
        .error("recipe json 解析失败")
        .detail("文件 " + path + " 第 " + line + " 行，字段 ingredient 应该是字符串")
        .advice("检查数据包生成器有没有把数组写成对象")
        .suspect("othermod")          // 可选，0..n 个
        .send();
```

## 3. 可用的方法

| 方法 | 用途 |
| --- | --- |
| `ObaApi.available()` | OBA 在不在、开没开。可选调用，返回 false 时后面全部是空操作 |
| `ObaApi.report(String modId)` | 开始一条报告，返回 `Builder` |
| `Builder.note / warn / error / fatal(String title)` | 严重程度，选一个 |
| `Builder.detail(String)` | 一行细节，可以调多次，最后按顺序拼 |
| `Builder.detailTail(Throwable)` | 把异常链末尾几帧贴上来 |
| `Builder.advice(String)` | 给玩家的建议，一句话 |
| `Builder.suspect(String modId)` / `suspect(List<String>)` | 你怀疑还有谁 |
| `Builder.send()` | 提交。永远不抛异常 |
| `ObaApi.failure(String modId, Throwable, String context)` | 异常快捷入口 |
| `ObaApi.note(String modId, String what)` | 一句话快捷入口 |
| `ObaApi.API_VERSION` | 现在是 `"1"`；签名变了会变 |

`modId` 用你自己的模组 id（小写、无空格）。OBA 用它来做去重和归并，写错了只会让报告归到别人头上。

## 4. 五条约定

1. **不要指望它成功。** 每个入口都是尽力而为，OBA 没装、被配置关掉、内部出错都只是少一条记录。
2. **不要在里面做耗时的事。** `send()` 只写内存里的环形队列，不碰磁盘、不联网。
3. **不要一次刷几百条。** 上限由 `api.maxReports` 控制（默认 200），超出后只提醒一次，后面的丢掉。
4. **不要放隐私。** 写进 `detail` 的东西会出现在报告文本里，玩家分享报告就等于分享这些内容。
   路径里的用户名、服务器地址、token 都不要写。
5. **严重程度请实事求是。** `fatal` 意味着「这个模组已经不能正常工作」，OBA 会把它排在最前面；
   只是配置缺失、能自动恢复的情况用 `note` 或 `warn`。

## 5. 玩家怎么看到

- 游戏内：`/oba api` 列出所有条目（前 22 条，超出提示去看文件）。
- 退出时：有一条以上时，OBA 会把它们写进当场的诊断报告。
- 命令行：`oba api` 同样能列出来，适合服务端。

## 6. 兼容性

接口从 OBA 2.1.0 起提供。`API_VERSION` 现在只到 `1`，加方法不会改它，删改方法才会。
如果你的模组只在某个版本区间里调它，用 `ObaApi.available()` 先探一下最稳。

```java
if (dev.oba.api.ObaApi.available()) {
    dev.oba.api.ObaApi.note("mymod", "loaded " + count + " recipes");
}
```

## 7. 参考实现

OBA 自己的规则库翻译、主动诊断都能被这个接口复用，但它们是引擎内部类，不推荐模组去调。
想看调用样例，仓库里 `engine/main/java/dev/oba/api/ObaApi.java` 的 Javadoc 是最新的。

## 玩家怎么看

- 游戏内 `/oba api` 列前 22 条，`/oba api save` 写一份 `logs/oba-modapi-<时间>.txt`。
- 命令行 `oba api` 打同一份说明，加 `--save` 写文件。
