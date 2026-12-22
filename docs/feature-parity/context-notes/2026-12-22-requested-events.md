# 2026-12-22 버킷 개발자가 원하는 이벤트 1차

- 새 이벤트: VaultStateChange·TrialSpawnerStateChange·SnifferStateChange(알림), CrafterCraft(Paper 와 같은 자리, 결과 만든 뒤), PlayerConnectionClose(인증 뒤 연결만, PlayerQuit 뒤).
- 까닭 추가: PlayerItemDamage·EntityDamageItem 의 cause()/other(), EntityDismount·VehicleExit 의 reason().
- 함께 고친 차이: 방어구 내구도(Player.hurtArmor·hurtHelmet)가 내구성 인챈트 확률(레벨 난수)과 PlayerItemDamage·PlayerItemBreak 이벤트 없이 깎이고 있었다. 이제 EnchantEffects.hurtStack 을 탄다. 불 저항 아이템(canBeHurtBy)은 여전히 안 본다.
- 함께 고친 것: 접속 종료로 내리는 일을 플러그인이 취소할 수 있었다(PlayerVehicleSave.onDisconnect).
- Bukkit 다리: CrafterCraftEvent, PlayerConnectionCloseEvent.
