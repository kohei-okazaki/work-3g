# Spring の実装

- DI対象のフィールドは原則として `private final` とし、ローワーキャメルケースで命名する。
- 既存の Controller、Service、Mapper/Repository、DTO 等の責務・命名・例外処理を踏襲する。

## サービスクラス
 - Serviceインターフェースとそれを実装したServiceImplクラスを用意すること。
 - ServiceImplクラスのパッケージはServiceインターフェースのパッケージ.implとする。
