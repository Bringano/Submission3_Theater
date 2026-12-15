# Svar – Kotlin Spring Boot och JPA

## Del 1: Kotlin och Spring Boot

### 1. MainController och Spring MVC

#### a) Syftet med MainController

MainController tar emot anropen från webbläsaren och bestämmer vad som ska
hända. Den gör inte jobbet själv, utan tar hjälp av tjänsterna och skickar
resultatet vidare till vyn.

##### Model

Model används för att skicka data från controllern till vyn. I homePage()
lägger jag en ny CheckAvailabilityBackingBean i modellen med namnet "bean":

```kotlin
model.addAttribute("bean", CheckAvailabilityBackingBean())
```

##### Vyn (Thymeleaf)

Controllern returnerar vynamnet "seatBooking", och Thymeleaf hämtar då
seatBooking.html. Thymeleaf läser bean:en ur modellen med
th:object="${bean}" och fyller i sidan på servern, t.ex. menyerna med
platsnummer och rader. Webbläsaren får sedan vanlig HTML.

##### TheaterService och BookingService

Tjänsterna skickas in via controllerns konstruktor. TheaterService hittar
platsen med find(), och BookingService kollar om den är ledig med
isSeatFree().

```kotlin
class MainController(
    private val theaterService: TheaterService,
    private val bookingService: BookingService
)
```

#### b) När formuläret skickas

1. Användaren väljer plats och rad och klickar på knappen.
2. Webbläsaren skickar ett POST-anrop till /checkAvailability.
3. Spring fyller i en CheckAvailabilityBackingBean med de valda värdena
   via @ModelAttribute("bean").
4. checkAvailability() hittar platsen med theaterService.find().
   Finns den inte blir resultatet "Seat not found".
5. Finns platsen kollar bookingService.isSeatFree() om den är ledig,
   och svaret sparas i bean.result.
6. Bean:en läggs i modellen och vyn "seatBooking" returneras.
7. Thymeleaf visar sidan igen, nu med resultatet under formuläret.

### 2. Kotlin jämfört med Java

Efter att ha jobbat med Java ett tag syns fördelarna med Kotlin tydligt.
De främsta är:

##### Mindre kod

I Kotlin skapas fält, konstruktor och getters direkt i klassens rubrik.
Seat-klassen blir bara några rader, medan Java hade behövt fält, en
konstruktor och fyra getters.

```kotlin
class Seat(
    val row: Char, val num: Int, val price: Double,
    val description: String
)
```

##### String templates

Värden kan sättas in direkt i en sträng med $, i stället för att
plussa ihop strängar som i Java.

```kotlin
override fun toString(): String = "Seat $row-$num $$price ($description)"
```

##### Enklare dependency injection

Tjänsterna skrivs direkt i konstruktorn med private val. I Java hade jag
behövt skriva fälten, konstruktorn och tilldelningarna för sig.

```kotlin
class MainController(
    private val theaterService: TheaterService,
    private val bookingService: BookingService
)
```

### 3. Förbättra find()

#### a) Problemet

Den ursprungliga funktionen ser ut så här:

```kotlin
fun find(num: Int, row: Char): Seat {
    return seats.first { it.row == row && it.num == num }
}
```

first() letar igenom listan och returnerar den första platsen där rad och
platsnummer stämmer. Problemet är vad som händer när ingen plats stämmer.
Returtypen är Seat utan frågetecken, så funktionen lovar att alltid lämna
tillbaka en riktig plats. Den får alltså inte returnera null, och då har
first() inget annat val än att kasta ett NoSuchElementException. Ingen
fångar undantaget, så användaren får en felsida med status 500.

I formuläret går det bara att välja platser som finns, 1–36 och A–O.
Däremot kan vem som helst skicka ett eget POST-anrop utan formuläret.
Då kraschar programmet med NoSuchElementException.

```
"status":500, "error":"Internal Server Error"
java.util.NoSuchElementException:
    Collection contains no element matching the predicate.
    at ...services.TheaterService.find(TheaterService.kt:48)
    at ...control.MainController.checkAvailability(MainController.kt:31)
```

#### b) Förbättrad funktion

```kotlin
fun find(num: Int, row: Char): Seat? {
    return seats.firstOrNull { it.row == row && it.num == num }
}
```

Jag gjorde två ändringar. Returtypen blev Seat? i stället för Seat, där
frågetecknet betyder att funktionen får returnera null. Sedan bytte jag
first() mot firstOrNull(), som returnerar null när ingen plats matchar i
stället för att krascha. Funktionen säger alltså nu ärligt att den kanske
inte hittar något.

#### c) Påverkade delar av koden

Det enda stället som anropar find() är checkAvailability() i
MainController. Där skickas platsen vidare till BookingService:

```kotlin
val available = bookingService.isSeatFree(selectedSeat)
```

Så fort jag ändrade returtypen blev den här raden röd. isSeatFree() tar
emot en Seat, men selectedSeat kan nu vara null, vilket metoden inte accepterar.

#### d) Uppdaterad kod i MainController

```kotlin
@PostMapping("/checkAvailability")
fun checkAvailability(
    @ModelAttribute("bean") bean: CheckAvailabilityBackingBean,
    model: Model
): String {
    val selectedSeat = theaterService.find(
        bean.selectedSeatNum,
        bean.selectedSeatRow
    )
    bean.result = if (selectedSeat == null) {
        "Seat not found"
    } else {
        val available = bookingService.isSeatFree(selectedSeat)
        if (available) "$selectedSeat is available"
        else "$selectedSeat is booked"
    }
    model.addAttribute("bean", bean)
    return "seatBooking"
}
```

Först kollar jag om find() hittade någon plats. Är selectedSeat null blir
resultatet "Seat not found". I else-delen behandlas variabeln då automatiskt
som en vanlig Seat, vilket kallas smart cast, och därför kan den skickas
till isSeatFree() utan problem.

## Del 2: Kotlin JPA

### 1. Seat och SeatRepository

Seat är en entitet, alltså en klass som motsvarar en tabell i databasen.
Varje Seat-objekt blir en rad i tabellen SEATS, och varje egenskap blir en
kolumn.

SeatRepository använder jag för att spara och hämta platser. Det är ett
interface som ärver JpaRepository, och Spring skapar implementationen
själv. Jag får därför metoder som save(), saveAll() och findAll() utan att
skriva dem.

```kotlin
interface SeatRepository : JpaRepository<Seat, Long>
```

##### Samverkan med Hibernate och databasen

Hibernate sköter kopplingen mellan objekten och databasen. När appen
startar läser Hibernate annoteringarna i Seat och skapar tabellen.

När jag anropar en metod i SeatRepository skickas anropet vidare till
Hibernate, som skriver SQL-frågan och kör den mot H2. Svaret görs sedan om
till Seat-objekt igen. Jag skriver alltså aldrig någon SQL själv.

```
TheaterService -> SeatRepository -> Hibernate -> SQL -> H2
```

### 2. Nullsäkerhet i Kotlin och JPA

##### Nullable och non-nullable

I Kotlin får en variabel inte vara null om man inte säger det. En typ
utan frågetecken, t.ex. Int, måste alltid ha ett värde. Med frågetecken,
t.ex. Long?, får den vara null. Kompilatorn håller koll på skillnaden.

```kotlin
var num: Int = 0          // får aldrig vara null
var id: Long? = null      // får vara null
```

##### Varför id:t är nullable

En plats som precis har skapats i TheaterService har inget id, eftersom
det är databasen som skapar id:t när platsen sparas. Fram till dess måste
id kunna vara null. Därför är typen Long? med startvärdet null.

##### Hantera ett värde som kan vara null

Kotlin låter mig inte använda ett nullable värde som om det vore säkert.
Jag måste först kontrollera det. När find() returnerade Seat? i Del 1
kollade jag i checkAvailability() om platsen var null:

```kotlin
bean.result = if (selectedSeat == null) {
    "Seat not found"
} else {
    val available = bookingService.isSeatFree(selectedSeat)
    ...
}
```

### 3. Skapa initial data

```kotlin
@GetMapping("/bootstrap")
fun createInitialData(model: Model): String {
    val seats = theaterService.seats
    seatRepository.saveAll(seats)
    return homePage(model)
}
```

##### Varifrån kommer platserna?

Från TheaterService. När Spring skapar tjänsten körs init-blocket, som
loopar igenom 15 rader och 36 platser och räknar ut pris och beskrivning
för varje plats. seats ger en kopia av listan med alla 540 platser.

##### Vad gör saveAll()?

saveAll() sparar alla objekt i listan på en gång. Metoden finns redan i
JpaRepository, så jag behöver inte skriva den i SeatRepository, bara anropa
den.

##### Hur sparas informationen?

Hibernate gör en INSERT för varje plats i tabellen SEATS. Databasen skapar
id:t, och Hibernate sätter det sedan på objektet. Eftersom databasen
ligger i en fil (theater.mv.db) finns platserna kvar efter omstart.

##### Vad händer när homePage(model) anropas?

homePage() anropas som en vanlig metod. Den lägger en ny
CheckAvailabilityBackingBean i modellen och returnerar "seatBooking", så
startsidan med formuläret visas direkt efter att platserna sparats.

### 4. Hämta platser från databasen

```kotlin
fun findBySeatRow(seatRow: Char): List<Seat>
```

Spring Data läser metodnamnet och delar upp det. findBy betyder att det är
en sökning, och SeatRow är egenskapen i Seat som ska jämföras med
parametern. Metoden blir alltså samma sak som:

```sql
SELECT *
FROM seats
WHERE seat_row = ?
```

Den returnerar en List eftersom en rad har flera platser. Namnet måste
matcha egenskapen i Seat exakt, annars startar inte appen. Vill jag söka
på flera egenskaper kan jag lägga ihop dem med And, som i
findBySeatRowAndNum().

### 5. Vanlig klass eller data class?

En data class genererar automatiskt equals(), hashCode(), toString() och
copy() utifrån alla egenskaper i konstruktorn. Det passar bra för vanliga
dataobjekt, men inte för en entitet, där det är id:t som avgör vilken rad
i databasen objektet hör till.

##### equals() och hashCode()

De jämför alla egenskaper, även id. Innan en plats sparas är id null, och
efter att den sparats får den ett värde. Hashkoden ändras alltså när
objektet sparas, vilket kan göra att objektet "försvinner" i t.ex. ett
HashSet. Två osparade platser med samma värden räknas dessutom som samma
objekt, trots att de ska bli två olika rader i databasen.

##### copy()

copy() skapar ett nytt objekt med samma id. Då finns det plötsligt två
objekt som säger sig vara samma rad i databasen, och Hibernate vet inte
vilket som gäller.

### 6. Databasgenererade ID:n

```kotlin
@field:Id
@field:GeneratedValue(strategy = GenerationType.IDENTITY)
var id: Long? = null
```

##### Vad annoteringarna gör

@Id markerar att id är tabellens primärnyckel. @GeneratedValue betyder att
jag inte sätter värdet själv, utan att det skapas automatiskt. Med
IDENTITY är det databasen som räknar upp id:t, 1, 2, 3 osv.

##### När id:t får sitt värde

När platsen sparas, t.ex. med saveAll(). Hibernate skickar en INSERT till
databasen, databasen skapar id:t och Hibernate sätter sedan värdet på
objektet.

##### Varför Long? och null

Innan platsen har sparats finns det inget id, så det måste kunna vara
null. Därför är typen Long? och startvärdet null. Det gör också att jag
kan skapa en plats utan att ange något id, som i TheaterService. Spring
Data använder dessutom null för att avgöra att objektet är nytt och ska
sparas med INSERT, inte uppdateras.