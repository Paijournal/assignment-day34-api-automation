package tests;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.io.File;
import java.io.IOException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

public class SportReservationTest {

    private String token;
    private String bookingId;

    // 1. MEWAJIBKAN STATIC: Agar aman saat lifecycle TestNG menjalankan DataProvider
    private static final String BASE_URL = "https://sport-reservation-api-bootcamp.do.dibimbing.id";

    @BeforeClass
    public void setup() {
        RestAssured.baseURI = BASE_URL;
    }

    // ==========================================
    // 1. AUTHENTICATION & LOGIN
    // ==========================================
    @Test(priority = 1)
    public void loginAndGetTokenTest() {
        Map<String, String> loginPayload = new HashMap<>();
        loginPayload.put("email", "rifaimillah@gmail.com");
        loginPayload.put("password", "admin123");

        Response response = RestAssured.given()
                .contentType(ContentType.JSON)
                .body(loginPayload)
                .when()
                .post("/api/v1/login");

        response.then().statusCode(200);

        JsonPath jsonPath = response.jsonPath();
        token = jsonPath.getString("data.token");

        Assert.assertNotNull(token, "Token tidak boleh null!");
        System.out.println("====== STEP 1 PASSED: Token didapatkan ======");
    }

    // ==========================================
    // 2. DATA-DRIVEN PROVIDER
    // ==========================================
    @DataProvider(name = "reservationDataProvider")
    public Object[][] getReservationData() throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        File file = new File("src/test/resources/data/reservation_data.json");
        Map<String, Object>[] maps = mapper.readValue(file, Map[].class);

        Object[][] data = new Object[maps.length][1];
        for (int i = 0; i < maps.length; i++) {
            data[i][0] = maps[i];
        }
        return data;
    }

    // ==========================================
    // 3. CRUD: CREATE BOOKING
    // ==========================================
    @Test(priority = 2, dataProvider = "reservationDataProvider", dependsOnMethods = "loginAndGetTokenTest")
    public void createReservationTest(Map<String, Object> payload) {
        Map<String, Object> finalPayload = new HashMap<>();

        // Catatan: Jika court_id 1 atau 2 mengembalikan 404, coba ganti angka fallback di bawah ini (misal ke 3, 4, atau 5)
        if (payload.containsKey("court_id")) {
            finalPayload.put("court_id", Integer.parseInt(payload.get("court_id").toString()));
        } else if (payload.containsKey("courtNumber")) {
            finalPayload.put("court_id", Integer.parseInt(payload.get("courtNumber").toString()));
        } else {
            finalPayload.put("court_id", 3); // Fallback jika kosong, coba naikkan ID jika masih 404
        }

        finalPayload.put("date", payload.getOrDefault("date", payload.getOrDefault("reservationDate", "2026-06-10")));
        finalPayload.put("start_time", payload.getOrDefault("start_time", payload.getOrDefault("startTime", "10:00")));
        finalPayload.put("end_time", payload.getOrDefault("end_time", payload.getOrDefault("endTime", "12:00")));

        System.out.println("Mengirim Payload ke Server: " + finalPayload);

        Response response = RestAssured.given()
                .log().all()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(finalPayload)
                .when()
                .post("/api/v1/booking"); // <-- Hapus huruf 's' di sini

        response.then().log().all(); // Mencetak response dari server

        Assert.assertTrue(response.statusCode() == 201 || response.statusCode() == 200,
                "Gagal membuat booking! Status code: " + response.statusCode());

        bookingId = response.jsonPath().getString("data.id");
        if (bookingId == null) {
            bookingId = response.jsonPath().getString("data.bookingId");
        }

        System.out.println("====== STEP 2 PASSED: Booking Created, ID: " + bookingId + " ======");
    }

    // ==========================================
    // 4. CRUD: READ & SCHEMA VALIDATION
    // ==========================================
    @Test(priority = 3, dependsOnMethods = "createReservationTest")
    public void getReservationByIdTest() {
        Response response = RestAssured.given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/api/v1/bookings/" + bookingId);

        response.then().statusCode(200);
        response.then().body(matchesJsonSchemaInClasspath("schemas/booking_schema.json"));
        System.out.println("====== STEP 3 PASSED: Read & Schema Match ======");
    }

    // ==========================================
    // 5. CRUD: UPDATE STATUS
    // ==========================================
    @Test(priority = 4, dependsOnMethods = "getReservationByIdTest")
    public void updateReservationTest() {
        Map<String, Object> updatePayload = new HashMap<>();
        updatePayload.put("status", "CONFIRMED");

        Response response = RestAssured.given()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(updatePayload)
                .when()
                .put("/api/v1/bookings/" + bookingId);

        response.then().statusCode(200);
        System.out.println("====== STEP 4 PASSED: Update Berhasil ======");
    }

    // ==========================================
    // 6. CRUD: DELETE BOOKING
    // ==========================================
    @Test(priority = 5, dependsOnMethods = "updateReservationTest")
    public void deleteReservationTest() {
        Response response = RestAssured.given()
                .header("Authorization", "Bearer " + token)
                .when()
                .delete("/api/v1/bookings/" + bookingId);

        response.then().statusCode(200);
        System.out.println("====== STEP 5 PASSED: Delete Berhasil ======");
    }
}