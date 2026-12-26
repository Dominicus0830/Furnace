# 플러그인 클래스로더 (1.21.1)

## 플러그인 클래스로더 (Paper `PaperClassLoaderStorage`)

- Paper 플러그인은 자기 클래스로더를 `ConfiguredPluginClassLoader` 로 형변환하고, `PaperClassLoaderStorage.instance()` 의 전역 묶음(`getGlobalGroup`, 리플렉션)에서 다른 플러그인의 클래스를 찾는다. Typewriter 의 확장 로더가 그렇다. 전에는 로더가 서버 안쪽 클래스라 둘 다 안 됐다.
- 로더 몸통은 `furnace-api` 의 `PluginJarLoader` 로 옮겼다. 형식 어댑터가 `PluginFormat.classLoader` 로 자기 하위 클래스를 준다. plugin.yml 은 `org.bukkit.plugin.java.PluginClassLoader`, paper-plugin.yml 은 `PaperPluginClassLoader`. Furnace 플러그인은 서버의 기본 로더 그대로.
- `loadClass(이름, resolve, checkGlobal, checkLibraries)` 의 함정: checkGlobal=false 는 "이 플러그인의 것만"인데, Paper 의 라이브러리 로더는 서버를 부모로 두므로 checkLibraries=true 면 **서버의 클래스도 나온다**. 자기 라이브러리의 사본(slf4j 등)을 그대로 정의해 주면 `LinkageError`(한 이름에 클래스 둘)가 난다. 부모를 먼저 봐야 한다(`findForOthers`).
- 의존 관계(`isTransitiveDependency`)는 Paper `MetaDependencyTree` 대로: 플러그인 → 의존·선택 의존·내놓은 이름(provides). 내놓은 이름에서 그 플러그인의 의존으로는 이어지지 않는다.
- 핫 리로드·종료 때 옛 로더를 보관소에서 뺀다(`detached`). 남으면 다른 플러그인이 옛 클래스를 받는다.
- **Paper 와 다른 것:** 평범하게 클래스를 찾을 때는 예전처럼 모든 플러그인의 jar 를 본다. Paper 는 paper-plugin.yml 플러그인이 의존하지 않은 플러그인의 클래스를 못 보게 막는다. 보이는 것이 더 많을 뿐이라 되던 플러그인이 안 되는 일은 없다. 묶음(`getGroup().getClassByName`)으로 찾으면 Paper 와 같다.

## 수명주기 명령 디스패처

`LifecycleEvents.COMMANDS` 처리기에서 얻은 디스패처를 들고 있다가 나중에 루트에 노드를 붙이는 플러그인이 있다. Paper 는 받는다. Furnace 는 처리기 밖이면 "No lifecycle owner context is set" 으로 던졌다 → 부른 플러그인을 주인으로 삼아 받는다.

