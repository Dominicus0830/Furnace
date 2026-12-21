# Spigot 이름 대응표 번들 다시 만들기

`furnace-server/src/main/resources/furnace-mappings/spigot-names-1.21.1.tiny.gz` 는 PaperMC dev-bundle 안의 `data/mojang+yarn-spigot-reobf.tiny` 를 gzip 한 것이다(가공 없음).

```
curl -O https://repo.papermc.io/repository/maven-public/io/papermc/paper/dev-bundle/1.21.1-R0.1-SNAPSHOT/dev-bundle-1.21.1-R0.1-20250328.161643-128.zip
unzip -p dev-bundle-*.zip data/mojang+yarn-spigot-reobf.tiny | gzip -9 -n > furnace-server/src/main/resources/furnace-mappings/spigot-names-1.21.1.tiny.gz
```

서버는 첫 사용 때 `SpigotMappingBundle` 로 이것을 `server.txt`(Mojang→Spigot, ProGuard 형식)·`cl.csrg`·`members.csrg` 로 풀어 캐시(`<캐시>/spigot-mappings/1.21.1/bundled/`)에 둔다. 번들 해시가 바뀌면 다시 푼다.
