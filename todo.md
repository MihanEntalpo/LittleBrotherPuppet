# TODO

## Идея развития

Разделить текущую систему на два независимых слоя:

1. `Analyzer`
- только собирает Accessibility-события и дерево;
- показывает снапшоты в UI;
- экспортирует JSONL;
- не содержит пользовательской логики ограничений.

2. `Policy Runner`
- получает описание правил в YAML;
- разбирает дерево в осмысленные сущности;
- применяет политики к этим сущностям;
- при необходимости выполняет действия.

## Целевая архитектура

Логика должна быть разделена на 2 DSL-слоя:

1. `Entity/Classifiers DSL`
- превращает дерево узлов в сущности высокого уровня;
- отвечает на вопросы вроде:
  - это список чатов;
  - это личный чат;
  - это групповой чат;
  - это канал;
  - это канал `Colonelcassad`.

2. `Policy/Actions DSL`
- работает уже не с сырыми узлами, а с сущностями и извлечёнными атрибутами;
- отвечает на вопросы вроде:
  - в этот канал заходить можно;
  - в другие каналы нельзя;
  - в чат можно заходить, но не более 10 минут за час;
  - если правило нарушено, нажать кнопку назад.

## Почему именно так

Преимущества такого разделения:

- правила распознавания экранов можно переиспользовать в разных сценариях;
- бизнес-логика ограничений не смешивается с raw Accessibility-деревом;
- проще тестировать оффлайн на сохранённых снапшотах;
- проще объяснять пользователю, почему сработало конкретное правило.

## Предлагаемый pipeline

1. `Accessibility tree` приходит из Android.
2. Внутренний нормализатор строит удобную модель узлов.
3. `Classifier DSL` вычисляет:
- тип текущего экрана;
- атрибуты экрана;
- дополнительные признаки.
4. `Policy DSL` принимает решение:
- ничего не делать;
- показать уведомление;
- нажать кнопку;
- выйти назад;
- включить таймер ограничения.
5. `Action executor` выполняет разрешённые действия.

## Пример DSL для классификации

```yaml
entities:
  - id: chat_list
    when:
      all:
        - exists:
            viewId: "ru.oneme.app:id/chats_list_view"
        - exists:
            viewId: "ru.oneme.app:id/chats_list_folders_tabs"

  - id: dm_chat
    when:
      all:
        - exists:
            viewId: "ru.oneme.app:id/messages_list_recycler_view"
        - exists:
            viewId: "ru.oneme.app:id/oneme_message_input_edit_text"
        - text_equals:
            viewId: "ru.oneme.app:id/oneme_toolbar_subtitle"
            value: "В сети"

  - id: group_chat
    when:
      all:
        - exists:
            viewId: "ru.oneme.app:id/messages_list_recycler_view"
        - exists:
            viewId: "ru.oneme.app:id/oneme_message_input_edit_text"
        - text_matches:
            viewId: "ru.oneme.app:id/oneme_toolbar_subtitle"
            regex: ".*из.*в сети.*"

  - id: channel
    when:
      all:
        - exists:
            viewId: "ru.oneme.app:id/oneme_toolbar_subtitle"
        - text_matches:
            viewId: "ru.oneme.app:id/oneme_toolbar_subtitle"
            regex: "\\d+(?: \\d+)* подписчик.*"
        - not_exists:
            viewId: "ru.oneme.app:id/oneme_message_input_edit_text"
```

## Пример извлечения атрибутов

```yaml
attributes:
  - id: title
    from:
      text_of:
        viewId: "ru.oneme.app:id/oneme_toolbar_title"

  - id: subtitle
    from:
      text_of:
        viewId: "ru.oneme.app:id/oneme_toolbar_subtitle"

  - id: channel_name
    when_entity: "channel"
    from:
      text_of:
        viewId: "ru.oneme.app:id/oneme_toolbar_title"
```

Ожидаемый результат работы классификатора:

```yaml
currentEntity: "channel"
attributes:
  title: "Colonelcassad"
  subtitle: "102 505 подписчиков"
  channel_name: "Colonelcassad"
```

## Пример DSL для политик

```yaml
policies:
  - id: leave_unapproved_channels
    when:
      all:
        - entity_is: "channel"
        - attr_not_in:
            key: "channel_name"
            values:
              - "Разрешённый канал"
              - "Colonelcassad"
    do:
      - click:
          viewId: "ru.oneme.app:id/oneme_left_icon_button"
```

## Пример тайм-лимита на чаты

```yaml
policies:
  - id: chat_time_limit
    when:
      all:
        - entity_in:
            values: ["dm_chat", "group_chat"]
        - time_spent_over:
            window: "1h"
            limit: "10m"
    do:
      - click:
          viewId: "ru.oneme.app:id/oneme_left_icon_button"
      - notify:
          text: "Лимит общения исчерпан"
```

## Пример встроенных условий

Минимальный набор встроенных примитивов:

- `exists`
- `not_exists`
- `text_equals`
- `text_matches`
- `content_description_matches`
- `attr_equals`
- `attr_in`
- `attr_not_in`
- `entity_is`
- `entity_in`
- `any`
- `all`
- `not`

## Пример встроенных действий

Минимальный набор действий:

- `click`
- `back`
- `notify`
- `cooldown`
- `log`

Важно:
- набор разрешённых действий должен быть ограниченным и предсказуемым;
- действия должны исполняться только через явный executor;
- нужен throttling и защита от циклов.

## Что нужно сделать дальше

1. Спроектировать внутреннюю модель дерева для интерпретатора правил.
2. Описать YAML schema для `Entity/Classifiers DSL`.
3. Описать YAML schema для `Policy/Actions DSL`.
4. Сделать evaluator для условий.
5. Сделать extractor атрибутов.
6. Сделать action executor.
7. Добавить throttling, cooldown и анти-loop guards.
8. Сделать оффлайн test runner на JSONL-снапшотах.
9. Сделать explain/debug output:
- какие условия совпали;
- какая сущность выбрана;
- почему сработала политика;
- почему действие было или не было выполнено.
10. Позже сделать UI-редактор правил поверх YAML, но не раньше стабилизации модели и синтаксиса.

## Важная идея

Главная цель не просто “скрипты”, а объяснимый rule engine.

Пользователь должен иметь возможность ответить на вопросы:

- почему это распознано как канал;
- почему это распознано как личный чат;
- почему выполнено именно это действие;
- почему политика не сработала;
- какие конкретно узлы дерева были использованы при распознавании.
