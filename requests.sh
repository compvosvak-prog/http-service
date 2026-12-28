#!/usr/bin/env bash
# Запускать на пустой базе с начальными значениями счётчиков. Ожидаемые статусы указаны в комментариях.

BASE=${BASE:-http://localhost:8080}
JSON='Content-Type: application/json'

section() { printf '\n\n########## %s ##########\n' "$1"; }

section "0. Проверка работы"
# 200
curl -i "$BASE/ping"

section "1. Создание клиентов"
# 201, id=1: Анна, 25 лет, есть права
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Анна","age":25,"hasDriverLicense":true}'
# 201, id=2: Петя, 15 лет (права по умолчанию false)
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Петя","age":15}'
# 201, id=3: Иван, 30 лет, есть права
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Иван","age":30,"hasDriverLicense":true}'

section "2. Создание транспорта (три типа)"
# 201, id=1, велосипед
curl -i -X POST "$BASE/vehicles" -H "$JSON" -d '{"type":"BIKE","model":"Stels Navigator"}'
# 201, id=2, самокат
curl -i -X POST "$BASE/vehicles" -H "$JSON" -d '{"type":"SCOOTER","model":"Xiaomi Mi 3"}'
# 201, id=3, автомобиль
curl -i -X POST "$BASE/vehicles" -H "$JSON" -d '{"type":"CAR","model":"Kia Rio"}'
# 201, id=4, ещё велосипед
curl -i -X POST "$BASE/vehicles" -H "$JSON" -d '{"type":"BIKE","model":"Forward"}'
# 201, id=5, автомобиль
curl -i -X POST "$BASE/vehicles" -H "$JSON" -d '{"type":"car","model":"Lada Vesta"}'
# 201, id=6, автомобиль
curl -i -X POST "$BASE/vehicles" -H "$JSON" -d '{"type":"CAR","model":"Skoda Rapid"}'

section "3. Получение"
# 200, весь список
curl -i "$BASE/vehicles"
# 200, один транспорт
curl -i "$BASE/vehicles/1"
# 200, весь список клиентов
curl -i "$BASE/customers"
# 200, один клиент
curl -i "$BASE/customers/1"

section "4. Фильтрация списков"
# 200, только велосипеды (1 и 4)
curl -i "$BASE/vehicles?type=BIKE"
# 200, только свободные
curl -i "$BASE/vehicles?status=AVAILABLE"
# 200, подстрока в модели без учёта регистра (Kia Rio)
curl -i "$BASE/vehicles?q=kia"
# 200, несколько условий сразу: свободные автомобили (3, 5, 6)
curl -i "$BASE/vehicles?type=car&status=available"
# 200, пока никто ничего не арендовал: пустой список
curl -i "$BASE/vehicles?renterId=1"
# 200, клиенты с правами (1 и 3)
curl -i "$BASE/customers?hasLicense=true"
# 200, клиенты от 20 лет (1 и 3)
curl -i "$BASE/customers?minAge=20"
# 200, поиск по части имени без учёта регистра (кириллица в URL закодирована, это "анн"): Анна
curl -i "$BASE/customers?q=%D0%B0%D0%BD%D0%BD"
# 200, клиенты, у которых сейчас нет аренды (все трое)
curl -i "$BASE/customers?renting=false"

section "5. Изменение (PUT заменяет объект целиком)"
# 200, переименовать велосипед
curl -i -X PUT "$BASE/vehicles/1" -H "$JSON" -d '{"type":"BIKE","model":"Stels Navigator 2"}'
# 200, Пете исполнилось 16
curl -i -X PUT "$BASE/customers/2" -H "$JSON" -d '{"name":"Пётр","age":16}'

section "6. Операция «выдать транспорт»"
# 200, Анна берёт велосипед 1
curl -i -X POST "$BASE/vehicles/1/rent" -H "$JSON" -d '{"customerId":1}'
# 200, Анна берёт автомобиль 3 (теперь у неё 2 единицы: максимум)
curl -i -X POST "$BASE/vehicles/3/rent" -H "$JSON" -d '{"customerId":1}'
# 422, третью единицу Анне нельзя (лимит 2)
curl -i -X POST "$BASE/vehicles/4/rent" -H "$JSON" -d '{"customerId":1}'
# 409, велосипед 1 уже у Анны
curl -i -X POST "$BASE/vehicles/1/rent" -H "$JSON" -d '{"customerId":3}'
# 422, Пете 16 лет и нет прав: автомобиль не дадут
curl -i -X POST "$BASE/vehicles/5/rent" -H "$JSON" -d '{"customerId":2}'
# 200, а самокат (с 16 лет) Пете можно
curl -i -X POST "$BASE/vehicles/2/rent" -H "$JSON" -d '{"customerId":2}'
# 200, Иван берёт автомобиль 5
curl -i -X POST "$BASE/vehicles/5/rent" -H "$JSON" -d '{"customerId":3}'
# 422, вторую машину одновременно нельзя (не больше одного автомобиля)
curl -i -X POST "$BASE/vehicles/6/rent" -H "$JSON" -d '{"customerId":3}'

section "7. Состояние после аренды: связь ресурсов и фильтры"
# 200, что на руках у Анны (1 и 3)
curl -i "$BASE/customers/1/vehicles"
# 200, всё арендованное (1, 2, 3, 5)
# Поле renter содержит сведения о клиенте для каждой аренды
curl -i "$BASE/vehicles?status=RENTED"
# 200, транспорт Анны через фильтр
curl -i "$BASE/vehicles?renterId=1"
# 200, клиенты с арендой (1, 2, 3)
curl -i "$BASE/customers?renting=true"

section "8. Правила при изменении и удалении"
# 422, нельзя менять тип транспорта
curl -i -X PUT "$BASE/vehicles/1" -H "$JSON" -d '{"type":"SCOOTER","model":"Stels"}'
# 422, нельзя «отобрать» права у Анны, пока у неё арендована машина
curl -i -X PUT "$BASE/customers/1" -H "$JSON" -d '{"name":"Анна","age":25,"hasDriverLicense":false}'
# 409, нельзя удалить арендованный транспорт
curl -i -X DELETE "$BASE/vehicles/1"
# 409, нельзя удалить клиента с невозвращённым транспортом
curl -i -X DELETE "$BASE/customers/1"

section "9. Операция «вернуть транспорт» (стоимость зависит от типа)"
# 400, аренда продолжается
curl -i -X POST "$BASE/vehicles/1/return" -H "$JSON" -d '{'
# 400, JSON null не является пустым объектом
curl -i -X POST "$BASE/vehicles/1/return" -H "$JSON" -d 'null'
# 200, аренда всё ещё активна
curl -i "$BASE/vehicles/1"
# 200, велосипед: 150 за начатый час
curl -i -X POST "$BASE/vehicles/1/return"
# 409, повторный возврат
curl -i -X POST "$BASE/vehicles/1/return"
# 409, транспорт 4 никто не брал
curl -i -X POST "$BASE/vehicles/4/return"
# 200, автомобиль: 300 + 600 за начатый час -> cost=900
curl -i -X POST "$BASE/vehicles/3/return"
# 200, самокат: минимум 50 -> cost=50
curl -i -X POST "$BASE/vehicles/2/return"
# 200, автомобиль Ивана
curl -i -X POST "$BASE/vehicles/5/return"
# 200, у Анны накопилось totalSpent=1050
curl -i "$BASE/customers/1"
# 200, после возврата Анне можно снова менять данные
curl -i -X PUT "$BASE/customers/1" -H "$JSON" -d '{"name":"Анна","age":25,"hasDriverLicense":false}'

section "10. Удаление"
# 204
curl -i -X DELETE "$BASE/vehicles/1"
# 404, уже удалён
curl -i "$BASE/vehicles/1"
# 404, повторное удаление
curl -i -X DELETE "$BASE/vehicles/1"
# 204
curl -i -X DELETE "$BASE/customers/2"
# 404
curl -i "$BASE/customers/2"
# 404, нельзя взять транспорт на удалённого клиента
curl -i -X POST "$BASE/vehicles/4/rent" -H "$JSON" -d '{"customerId":2}'

section "11. Ошибки: несуществующие ресурсы и адреса"
# 404
curl -i "$BASE/vehicles/999"
# 404
curl -i "$BASE/customers/999"
# 404
curl -i "$BASE/customers/999/vehicles"
# 404, аренда несуществующего транспорта
curl -i -X POST "$BASE/vehicles/999/rent" -H "$JSON" -d '{"customerId":1}'
# 404, аренда несуществующим клиентом
curl -i -X POST "$BASE/vehicles/4/rent" -H "$JSON" -d '{"customerId":999}'
# 404, неизвестный адрес
curl -i "$BASE/nothing"
# 404, пустой сегмент в пути
curl -i "$BASE/vehicles//1"

section "12. Ошибки: некорректный идентификатор"
# 400, не число
curl -i "$BASE/vehicles/abc"
# 400, отрицательное
curl -i "$BASE/vehicles/-1"
# 400, слишком длинное число
curl -i "$BASE/customers/99999999999999999999999"

section "13. Ошибки: неподдерживаемые методы"
# 405 + заголовок Allow
curl -i -X DELETE "$BASE/vehicles"
# 405
curl -i -X PATCH "$BASE/vehicles/4"
# 405
curl -i -X GET "$BASE/vehicles/4/rent"
# 405
curl -i -X PUT "$BASE/customers"
# 405
curl -i -X POST "$BASE/ping"

section "14. Ошибки: некорректное тело запроса"
# 400, не JSON
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name": "Анна", '
# 400, пустое тело
curl -i -X POST "$BASE/customers" -H "$JSON"
# 400, JSON, но не объект
curl -i -X POST "$BASE/customers" -H "$JSON" -d '[1,2,3]'
# 400, null вместо объекта
curl -i -X POST "$BASE/customers" -H "$JSON" -d 'null'
# 400, нет обязательного поля age
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Без возраста"}'
# 400, возраст строкой
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Анна","age":"25"}'
# 400, возраст дробный
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Анна","age":25.5}'
# 400, возраст вне диапазона
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Анна","age":-5}'
# 400, возраст огромный
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Анна","age":99999999999999999999}'
# 400, пустое имя
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"   ","age":20}'
# 400, права не булевы
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Анна","age":20,"hasDriverLicense":"yes"}'
# 400, лишнее поле (опечатка)
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Анна","age":20,"hasDriverLisense":true}'
# 400, неизвестный тип транспорта
curl -i -X POST "$BASE/vehicles" -H "$JSON" -d '{"type":"TRAIN","model":"Сапсан"}'
# 400, тип не строкой
curl -i -X POST "$BASE/vehicles" -H "$JSON" -d '{"type":1,"model":"X"}'
# 400, нет модели
curl -i -X POST "$BASE/vehicles" -H "$JSON" -d '{"type":"BIKE"}'
# 400, пустая модель
curl -i -X POST "$BASE/vehicles" -H "$JSON" -d '{"type":"BIKE","model":""}'
# 400, PUT без обязательных полей
curl -i -X PUT "$BASE/vehicles/4" -H "$JSON" -d '{}'
# 400, аренда без customerId
curl -i -X POST "$BASE/vehicles/4/rent" -H "$JSON" -d '{}'
# 400, customerId строкой
curl -i -X POST "$BASE/vehicles/4/rent" -H "$JSON" -d '{"customerId":"1"}'
# 400, аренда без тела
curl -i -X POST "$BASE/vehicles/4/rent"
# 400, глубоко вложенный JSON не роняет сервер
python3 -c 'print("["*30000)' | curl -i -X POST "$BASE/customers" -H "$JSON" --data-binary @-
# 413, слишком большое тело (100 КБ)
head -c 100000 /dev/zero | tr '\0' 'a' | curl -i -X POST "$BASE/customers" -H "$JSON" --data-binary @-

section "15. Ошибки: некорректные фильтры"
# 400, неизвестный тип
curl -i "$BASE/vehicles?type=TRAIN"
# 400, неизвестный статус
curl -i "$BASE/vehicles?status=BROKEN"
# 400, renterId не число
curl -i "$BASE/vehicles?renterId=abc"
# 400, неизвестный параметр (опечатка)
curl -i "$BASE/vehicles?tpye=BIKE"
# 400, повторяющийся параметр
curl -i "$BASE/vehicles?type=BIKE&type=CAR"
# 400, hasLicense не булево
curl -i "$BASE/customers?hasLicense=maybe"
# 400, minAge не число
curl -i "$BASE/customers?minAge=old"
# 400, битое процентное кодирование
curl -i "$BASE/customers?q=%zz"

section "16. Сервер всё ещё жив"
# 200
curl -i "$BASE/ping"
# 200, итоговое состояние
curl -i "$BASE/vehicles"
curl -i "$BASE/customers"


section "17. Дополнительные проверки Spring Boot"
# 400, JSON с лишним содержимым после объекта
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Ошибка","age":25} {}'
# 400, явный null вместо булева поля
curl -i -X POST "$BASE/customers" -H "$JSON" -d '{"name":"Ошибка","age":25,"hasDriverLicense":null}'
# 400, число за пределами допустимой длины id
curl -i "$BASE/vehicles/9999999999999999999"
# 200, завершающий слеш как в первом задании
curl -i "$BASE/vehicles/"
# 400, тело ровно 64 КБ проходит ограничение размера, но не является JSON
head -c 65536 /dev/zero | tr '\0' 'a' | curl -i -X POST "$BASE/customers" -H "$JSON" --data-binary @-
# 413, 64 КБ + 1 байт, в том числе при передаче chunked
head -c 65537 /dev/zero | tr '\0' 'a' | curl -i -X POST "$BASE/customers" -H "$JSON" -H 'Transfer-Encoding: chunked' --data-binary @-
# 200, сервер продолжает работать
curl -i "$BASE/ping"

# 415, 406, 400. Клиент не должен появиться в списке
curl -i "$BASE/customers" -H 'Content-Type: text/plain' -d '{"name":"Test","age":25}'
curl -i "$BASE/customers" -H "$JSON" -H 'Accept: application/xml' -d '{"name":"Test","age":25}'
curl -i "$BASE/customers" -H "$JSON" -d '{"name":"\u0000","age":25}'
curl -i "$BASE/customers?q=Test"
