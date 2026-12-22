+++
title = "서비스와 접근 목록"
description = "플러그인끼리 인터페이스로 만나는 서비스 레지스트리, 표준 권한·경제·플레이스홀더 서비스, OP·밴·화이트리스트."
+++

## 서비스 레지스트리

플러그인끼리 서로의 이름이 아니라 **인터페이스**를 통해 연결합니다. Bukkit 의 `ServicesManager`, Vault 와 같은 방식입니다. 예를 들어 경제 플러그인은 `EconomyService` 를 등록하고, 상점 플러그인은 어떤 경제 플러그인이 설치되어 있는지 몰라도 이 인터페이스만 사용하면 됩니다.

```java
import java.math.BigDecimal;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.service.EconomyService;
import org.domi.furnace.api.text.Text;

public final class Shop extends FurnacePlugin {

    void buy(Player player, BigDecimal price) {
        EconomyService eco = server().services().load(EconomyService.class);   // 없으면 null
        if (eco == null) {
            player.sendMessage(Text.text("경제 플러그인이 없습니다"));
            return;
        }
        // 경제 구현은 파일·DB 를 사용할 수 있으므로 비동기 실행기에서 호출한다
        tasks().runAsync(() -> {
            var r = eco.withdraw(player.uniqueId(), price);
            player.sendMessage(Text.text(r.success()
                    ? eco.format(price) + " 을 냈습니다. 남은 돈 " + eco.format(r.balance())
                    : "결제하지 못했습니다: " + r.error()));
        });
    }
}
```

서비스를 제공하는 쪽은 `register` 한 줄로 등록합니다.

```java
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.service.EconomyService;
import org.domi.furnace.api.service.ServicePriority;

public final class SimpleEconomy extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().services().register(EconomyService.class, new Bank(), this, ServicePriority.NORMAL);
    }
}

final class Bank implements EconomyService {

    private final Map<UUID, BigDecimal> balances = new ConcurrentHashMap<>();

    @Override public String name() { return "SimpleEconomy"; }
    @Override public String currencyNameSingular() { return "원"; }
    @Override public String currencyNamePlural() { return "원"; }
    @Override public int fractionalDigits() { return 0; }
    @Override public String format(BigDecimal amount) { return amount.toPlainString() + "원"; }
    @Override public boolean hasAccount(UUID p) { return balances.containsKey(p); }
    @Override public boolean createAccount(UUID p) { return balances.putIfAbsent(p, BigDecimal.ZERO) == null; }
    @Override public BigDecimal balance(UUID p) { return balances.getOrDefault(p, BigDecimal.ZERO); }

    @Override
    public Result withdraw(UUID p, BigDecimal amount) {
        BigDecimal now = balance(p);
        if (now.compareTo(amount) < 0) return Result.fail(amount, now, "잔액이 모자랍니다");
        BigDecimal after = now.subtract(amount);
        balances.put(p, after);
        return Result.ok(amount, after);
    }

    @Override
    public Result deposit(UUID p, BigDecimal amount) {
        BigDecimal after = balance(p).add(amount);
        balances.put(p, after);
        return Result.ok(amount, after);
    }
}
```

- 같은 서비스를 여러 플러그인이 등록하면 `load` 는 우선순위가 가장 높은 구현을 돌려주고, 우선순위가 같으면 먼저 등록된 구현을 돌려줍니다. 등록된 구현 전체는 `registrations(Class)` 로 확인합니다.
- 서비스를 제공한 플러그인이 비활성화되면 그 서비스는 자동으로 해제됩니다.
- 서비스가 등록되거나 해제되면 `ServiceRegisterEvent`·`ServiceUnregisterEvent` 가 발생합니다. 경제 플러그인이 나중에 켜지는 경우에도 이 이벤트로 등록 시점을 알 수 있습니다.
- 서비스 인터페이스는 제공하는 쪽과 사용하는 쪽이 모두 접근할 수 있는 곳(보통 API jar)에 있어야 합니다.

### 표준 서비스

| 인터페이스 | 역할 |
|---|---|
| `PermissionService` | UUID 로 권한 노드·그룹·접두사·접미사를 조회합니다(접속하지 않은 플레이어도 가능) |
| `EconomyService` | 계정·잔액·인출·입금·이체. 금액은 `BigDecimal` 이고, 실패는 예외가 아니라 `Result` 로 알려 줍니다 |
| `PlaceholderService` + `PlaceholderExpansion` | `%식별자_인자%` 형식의 문자열을 값으로 치환합니다. 확장(expansion)은 서비스에 등록하고, 사용하는 쪽은 `resolve`·`resolveOne` 을 호출합니다 |

이 세 서비스는 인터페이스만 정해져 있고, 구현은 플러그인이 등록합니다. 이 밖의 서비스가 필요하면 플러그인이 직접 인터페이스를 만들어 같은 방식으로 등록하면 됩니다.

## 값만 나누기: SharedData

인터페이스를 만들 만큼은 아니고 값 몇 개만 다른 플러그인과 나누고 싶을 때는 `server().sharedData()` 를 사용합니다. 키는 `이름공간:이름` 형식이고, 읽기는 누구나 할 수 있지만 쓰기와 삭제는 그 키를 처음 넣은 플러그인만 할 수 있습니다.

```java
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class Season extends FurnacePlugin {

    void publish() {
        var data = server().sharedData();
        data.put(this, "season:number", 4);
        data.update(this, "season:joined", old -> old == null ? 1 : (Integer) old + 1);   // 한 번에 읽고 쓴다
    }

    int read() {
        return server().sharedData().get("season:number", Integer.class).orElse(0);
    }
}
```

## OP·밴·화이트리스트

`server().access()` 는 서버 전체 목록을, `OfflinePlayer` 는 플레이어 한 명 단위를 다룹니다. 바닐라 명령(`/op`·`/ban`·`/whitelist`)과 같은 목록 파일을 읽고 씁니다.

```java
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class Moderation extends FurnacePlugin {

    void tempBan(UUID id, String reason) {
        server().offlinePlayer(id).ban(reason, Instant.now().plus(Duration.ofDays(3)), "Moderation");
    }

    void lockDown() {
        var access = server().access();
        access.setWhitelistEnabled(true);
        logger().info("화이트리스트 " + access.whitelisted().size() + "명, OP " + access.operators().size() + "명");
    }
}
```

- 플레이어 한 명: `opLevel()`·`setOpLevel(n)`·`isBanned()`·`banEntry()`·`ban(...)`·`unban()`·`isWhitelisted()`·`setWhitelisted(...)`.
- 서버 전체: `whitelisted()`·`operators()`·`bannedPlayers()`·`bannedIps()`·`banIp(...)`·`unbanIp(...)`·`reloadWhitelist()`.

`registrations(Class)` 가 돌려주는 항목은 `ServiceRegistration`(서비스, 제공자, 소유 플러그인, 우선순위)입니다.

## 관련 레퍼런스

- [서비스](ref:service) — `ServiceRegistry`·`SharedData`·`EconomyService`·`PermissionService`·`PlaceholderService`
- [접근 목록](ref:access) — `AccessLists`·`BanEntry`·`IpBanEntry`
- [권한](ref:permission) — `PermissionManager`·`PermissionOverride` 와 코어 권한 노드([명령](api:commands#권한))
