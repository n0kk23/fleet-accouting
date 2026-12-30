# Сервис учёта автопарка

REST API для импорта данных автопарка, просмотра транспорта, водителей и путевых листов, а также формирования отчётов по топливу, загрузке транспорта, техобслуживанию и нарушениям. Сервис написан на Java 21 и Spring Boot. Данные хранятся в PostgreSQL, запросы выполняются через jOOQ.

## Запуск

С Docker Compose приложение и PostgreSQL запускаются одной командой из корня репозитория.

```sh
docker compose up --build
```

API доступен на `http://localhost:8000`. Проверить работу сервиса и посмотреть количество записей в каждом наборе можно через `GET /health`.

```sh
curl -fsS http://localhost:8000/health
```

Для запуска без Docker нужны JDK 21 и работающий PostgreSQL с созданной базой. Укажите свои реквизиты в `DATABASE_URL`. Таблица создаётся при старте, порт по умолчанию — `8000`, его можно изменить через `PORT`.

```sh
export DATABASE_URL=postgresql://app:app@localhost:5432/app
./gradlew bootRun
```

## Импорт CSV

`POST /import/{dataset}` принимает multipart-запрос с CSV-файлом в поле `file`. Ответ содержит количество принятых, отклонённых и пропущенных строк, а также ошибки с номерами строк.

Примеры CSV лежат в [fleet/datasets/public](fleet/datasets/public). Команды ниже загружают все шесть наборов в порядке, подходящем для пустой базы.

```sh
for dataset in vehicles drivers fuel_norms waybills maintenance fuel_records; do
  curl -fsS -F "file=@fleet/datasets/public/${dataset}.csv" \
    "http://localhost:8000/import/${dataset}"
  printf '\n'
done
```

## Каталоги

| Эндпоинт | Что возвращает | Фильтры |
| --- | --- | --- |
| `GET /vehicles` | Список транспортных средств | `status`, `type`, `fuel_type` |
| `GET /drivers` | Список водителей | `status` |
| `GET /waybills` | Список путевых листов | `vehicle_id`, `driver_id`, `from`, `to` по дате выезда |
| `GET /vehicles/{id}` | Транспортное средство по ID | |
| `GET /drivers/{id}` | Водитель по ID | |
| `GET /waybills/{id}` | Путевой лист по ID | |

У списков есть пагинация через `limit` (от 1 до 1000, по умолчанию 100) и `offset` (по умолчанию 0). Даты передаются в формате `YYYY-MM-DD`. Границы периода включаются.

## Отчёты

| Эндпоинт | Что возвращает | Параметры |
| --- | --- | --- |
| `GET /reports/fuel` | Фактический и нормативный расход топлива, отклонения | `year`, `month` |
| `GET /reports/maintenance-due` | Статус ТО и пробег до следующего обслуживания на указанную дату | `as_of` в формате `YYYY-MM-DD` |
| `GET /reports/utilization` | Дни на линии, в ремонте и в простое | `year`, `month` |
| `GET /reports/drivers` | Рейсы, пробег и нарушения по водителям | `year`, `month` |
| `GET /reports/violations` | Список выявленных нарушений | Необязательные `type`, `from`, `to` |

Отчёты возвращают JSON по умолчанию. Для выгрузки в CSV добавьте `format=csv`.

```sh
curl -fsS 'http://localhost:8000/reports/fuel?year=2025&month=1&format=csv'
```
