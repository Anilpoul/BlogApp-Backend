package com.blogapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=${TEST_DB_URL}", "spring.datasource.username=${TEST_DB_USER}",
        "spring.datasource.password=${TEST_DB_PASSWORD}", "project.image=target/test-images",
        "app.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="})
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
@AutoConfigureMockMvc(printOnlyOnFailure = false, print = org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint.NONE)
class BlogApplicationTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate db;

    private record Account(int id, String bearer) {}

    static final java.util.concurrent.atomic.AtomicInteger modelCalls = new java.util.concurrent.atomic.AtomicInteger();
    static com.sun.net.httpserver.HttpServer server;

    @org.springframework.test.context.DynamicPropertySource
    static void localOnly(org.springframework.test.context.DynamicPropertyRegistry props) throws Exception {
        server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/v1/models/gpt-5.4-mini", exchange -> {
            byte[] bytes = new ObjectMapper().writeValueAsBytes(Map.of("id","gpt-5.4-mini","object","model"));
            exchange.getResponseHeaders().add("Content-Type","application/json");
            exchange.sendResponseHeaders(200,bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/v1/chat/completions", exchange -> {
            modelCalls.incrementAndGet();
            String prompt=new String(exchange.getRequestBody().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
            var wire=new ObjectMapper().readTree(prompt);
            if (!wire.has("max_completion_tokens") || wire.has("max_tokens") ||
                    !"none".equals(wire.path("reasoning_effort").asText()) ||
                    wire.path("temperature").asDouble()!=0.4) {
                exchange.sendResponseHeaders(400,-1);
                exchange.close();
                return;
            }
            if (prompt.contains("MOCK_UNAUTHORIZED") || prompt.contains("MOCK_BUSY")) {
                byte[] message="upstream information omitted".getBytes(java.nio.charset.StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(prompt.contains("MOCK_BUSY") ? 429 : 401,message.length);
                exchange.getResponseBody().write(message);
                exchange.close();
                return;
            }
            String answer=prompt.contains("provided excerpts") ? "Explanation [1]" : "Proposed title";
            if (prompt.contains("invalid citation")) answer="Bad reference [9]";
            if (prompt.contains("follow-up example")) answer="Follow-up answer [1]";
            byte[] bytes = """
                    {"id":"test","object":"chat.completion","created":123,"model":"stub",
                     "choices":[{"index":0,"message":{"role":"assistant","content":"%s"},"finish_reason":"stop"}],
                     "usage":{"prompt_tokens":10,"completion_tokens":2,"total_tokens":12}}
                    """.formatted(answer).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type","application/json");
            exchange.sendResponseHeaders(200,bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/v1/images/generations", exchange -> {
            var payload=new ObjectMapper().readTree(exchange.getRequestBody());
            if (payload.has("response_format") || !"png".equals(payload.path("output_format").asText())
                    || !payload.path("prompt").asText().contains("Article: Draft")) {
                exchange.sendResponseHeaders(400,-1);
                exchange.close();
                return;
            }
            var out = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2,2,1),"png",out);
            byte[] response = new ObjectMapper().writeValueAsBytes(Map.of("data",List.of(Map.of("b64_json",out.toByteArray()))));
            exchange.getResponseHeaders().add("Content-Type","application/json");
            exchange.sendResponseHeaders(200,response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.createContext("/v1/embeddings", exchange -> {
            var mapper=new ObjectMapper();
            var input=mapper.readTree(exchange.getRequestBody()).get("input");
            List<Object> data=new ArrayList<>();
            for(int i=0;i<input.size();i++) {
                data.add(Map.of("index",i,"embedding",input.get(i).asText().contains("noise") ?
                        List.of(0,1) : List.of(1,0)));
            }
            byte[] response=mapper.writeValueAsBytes(Map.of("data",data,"usage",Map.of("total_tokens",8)));
            exchange.getResponseHeaders().add("Content-Type","application/json");
            exchange.sendResponseHeaders(200,response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        props.add("app.ai.model",()->"gpt-5.4-mini");
        props.add("app.ai.temperature",()->0.4);
        props.add("app.ai.embedding-model",()->"test-vectors");
        props.add("app.ai.image-model",()->"stub-image");
        props.add("app.cover-delay-ms",()->3600000);
        server.start();
        props.add("app.ai.base-url",()->"http://127.0.0.1:"+server.getAddress().getPort());
        props.add("OPEN_API_KEY",()->"");
        props.add("app.ai.enabled",()->true);
        props.add("app.ai.daily-limit",()->2);
    }

    @org.junit.jupiter.api.AfterAll
    static void stopStub() {
        if (server != null) server.stop(0);
    }

    @Test void probeRequiresAdministratorAndDoesNotGenerate() throws Exception {
        var member=register(false);
        var admin=register(true);
        int before=modelCalls.get();
        String url="/api/ai/connectivity";
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).header("Authorization",member.bearer)).andExpect(status().isForbidden());
        mvc.perform(get(url).header("Authorization",admin.bearer)).andExpect(status().isNoContent());
        assertEquals(before,modelCalls.get());
        mvc.perform(get("/api/ai/status").header("Authorization",admin.bearer))
                .andExpect(jsonPath("$.history").isEmpty()).andExpect(jsonPath("$.remaining").value(2));
    }

    @Test void providerErrorsStaySeparateFromApplicationAuthentication() throws Exception {
        var user=register(false);
        int before=modelCalls.get();
        for (int code:List.of(401,429)) {
            String body=json.writeValueAsString(Map.of("requestId",UUID.randomUUID(),"consent",true,
                    "task","DRAFT","brief",code==401 ? "MOCK_UNAUTHORIZED" : "MOCK_BUSY"));
            mvc.perform(post("/api/ai/writing").contentType("application/json").content(body))
                    .andExpect(status().isUnauthorized());
            mvc.perform(post("/api/ai/writing").header("Authorization",user.bearer).contentType("application/json")
                    .content(body)).andExpect(status().is(code==401 ? 502 : 429))
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("AI provider")))
                    .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("upstream information"))));
        }
        assertEquals(before+2,modelCalls.get());
        mvc.perform(get("/api/ai/status").header("Authorization",user.bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.history[0].state").value("FAILED"));
    }

    @Test void suggestionsRequireConsentAndReserveOnlyOnce() throws Exception {
        var owner = register(false);
        var other = register(false);
        String auth = "Authorization";
        String path = "/api/ai/writing";
        String key = UUID.randomUUID().toString();
        String request = json.writeValueAsString(Map.of("requestId",key,"consent",true,"title","",
                "task","TITLE","content","Demo","brief",""));
        mvc.perform(get("/api/ai/status")).andExpect(status().isUnauthorized());
        mvc.perform(post(path).header(auth,owner.bearer).contentType("application/json")
                .content(request.replace("\"consent\":true","\"consent\":false"))).andExpect(status().isBadRequest());
        int before = modelCalls.get();
        for (int i=0;i<2;i++) {
            mvc.perform(post(path).header(auth,owner.bearer).contentType("application/json").content(request))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.text").value("Proposed title"))
                    .andExpect(jsonPath("$.remaining").value(1));
        }
        assertEquals(before+1,modelCalls.get());
        mvc.perform(post(path).header(auth,owner.bearer).contentType("application/json")
                .content(request.replace("Demo","Changed"))).andExpect(status().isConflict());
        mvc.perform(get("/api/ai/status").header(auth,other.bearer))
                .andExpect(jsonPath("$.remaining").value(2)).andExpect(jsonPath("$.history").isEmpty());
        mvc.perform(get("/api/ai/status").header(auth,owner.bearer)).andExpect(jsonPath("$.history[0].tokens").value(12));
        for (int code : List.of(200,429)) {
            mvc.perform(post(path).header(auth,owner.bearer).contentType("application/json")
                    .content(request.replace(key,UUID.randomUUID().toString()))).andExpect(status().is(code));
        }
        assertEquals(before+2,modelCalls.get());
    }

    private Account register(boolean admin, Integer... categories) throws Exception {
        String email = UUID.randomUUID() + "@admin.com";
        String body = json.writeValueAsString(Map.of("email", email, "name", "Alice",
                "password", "Good123!", "categoryIds", categories, "roles", List.of("ROLE_ADMIN"), "id", 123456));
        var result = mvc.perform(post("/api/users/register").contentType("application/json").content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.roles[0]").value("ROLE_USER")).andReturn();
        int id = json.readTree(result.getResponse().getContentAsString()).get("id").asInt();
        assertNotEquals(123456, id);
        mvc.perform(post("/api/users/register").contentType("application/json").content(body))
                .andExpect(status().isConflict());
        if (admin) db.update("update user_roles set roles='ROLE_ADMIN' where user_id=?", id);
        var login = mvc.perform(post("/api/users/login").contentType("application/json")
                .content(json.writeValueAsString(Map.of("username", email, "password", "Good123!"))))
                .andExpect(status().isOk()).andReturn();
        return new Account(id, "Bearer " + json.readTree(login.getResponse().getContentAsString()).get("token").asText());
    }

    @Test void contextLoads() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mvc.perform(get("/api/posts").param("pageSize", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/posts").param("sortBy", "unknown")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/1").header("Authorization", "Bearer malformed"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        mvc.perform(post("/api/users/login").contentType("application/json")
                .content("{\"username\":\"unknown\",\"password\":\"wrong\"}")).andExpect(status().isUnauthorized());
    }

    @Test void profileKeepsLoginEmailAndSession() throws Exception {
        var owner = register(false);
        var other = register(false);
        var admin = register(true);
        String url = "/api/users/" + owner.id;
        String email = db.queryForObject("select email from users where id=?", String.class, owner.id);
        String changes = json.writeValueAsString(Map.of("name", "New name", "about", "I write about Java."));
        mvc.perform(put(url).contentType("application/json").content(changes)).andExpect(status().isUnauthorized());
        mvc.perform(put(url).header("Authorization", other.bearer).contentType("application/json")
                .content(changes)).andExpect(status().isForbidden());
        for (var actor : List.of(owner, admin)) {
            mvc.perform(put(url).header("Authorization", actor.bearer).contentType("application/json")
                    .content(json.writeValueAsString(Map.of("name", "Unwanted", "email", "changed@example.org"))))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(get(url).header("Authorization", owner.bearer)).andExpect(jsonPath("$.name").value("Alice"));
        mvc.perform(put(url).header("Authorization", owner.bearer).contentType("application/json").content(changes))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
        mvc.perform(get(url).header("Authorization", owner.bearer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New name")).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.about").value("I write about Java."));
    }
    @Test void profileAndLogout() throws Exception {
        var user = register(false);
        String body = "{\"name\":\"Jane\",\"email\":\"jane@example.org\",\"roles\":[\"ROLE_ADMIN\"]}";
        mvc.perform(put("/api/users/0").header("Authorization", user.bearer)
                .contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(get("/api/dashboard").header("Authorization", user.bearer)).andExpect(status().isForbidden());
        String email = db.queryForObject("select email from users where id=?", String.class, user.id);
        mvc.perform(put("/api/users/" + user.id).header("Authorization", user.bearer)
                .contentType("application/json").content(body.replace("jane@example.org", email)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.roles[0]").value("ROLE_USER"))
                .andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(post("/api/users/logout").header("Authorization", user.bearer)).andExpect(status().isOk());
        mvc.perform(get("/api/users/" + user.id).header("Authorization", user.bearer))
                .andExpect(status().isUnauthorized());
    }

    @Test void categoryPermissionsAndPostValidation() throws Exception {
        var user = register(false);
        var admin = register(true);
        String body = "{\"categoryTitle\":\"Tutorials\",\"categoryDescription\":\"Tutorials about Java\"}";
        mvc.perform(post("/api/categories/").header("Authorization", user.bearer)
                .contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(post("/api/categories/").header("Authorization", admin.bearer)
                .contentType("application/json").content(body)).andExpect(status().isCreated());
        mvc.perform(post("/api/user/" + user.id + "/category/0/posts").header("Authorization", user.bearer)
                .param("postTitle", " ").param("content", "Body")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/user/" + admin.id + "/category/0/posts").header("Authorization", user.bearer)
                .param("postTitle", "Title").param("content", "Body")).andExpect(status().isForbidden());
        mvc.perform(get("/api/posts").param("pageNumber", "-1")).andExpect(status().isBadRequest());
    }

    @Test void articleLimitCountsTextareaNewlinesOnce() throws Exception {
        var owner = register(false);
        int category = db.queryForObject("insert into categories(title) values ('Limits') returning category_id", Integer.class);
        String create = "/api/publication/user/" + owner.id + "/category/" + category + "/posts";
        String text = ("x".repeat(24) + "\n").repeat(400);
        String multipartText = text.replace("\n", "\r\n");
        var response = mvc.perform(multipart(create).header("Authorization", owner.bearer)
                .param("status", "DRAFT").param("postTitle", "Boundary").param("content", multipartText))
                .andExpect(status().isCreated()).andReturn().getResponse();
        int id = json.readTree(response.getContentAsString()).get("postId").asInt();
        mvc.perform(get("/api/posts/" + id).header("Authorization", owner.bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").value(text));
        mvc.perform(multipart(create).header("Authorization", owner.bearer)
                .param("postTitle", "Too long").param("content", multipartText + "x"))
                .andExpect(status().isBadRequest());
    }

    @Test void readerChoicesAndBookmarksArePersonal() throws Exception {
        int a = db.queryForObject("insert into categories(title) values ('Travel') returning category_id", Integer.class);
        int b = db.queryForObject("insert into categories(title) values ('Food') returning category_id", Integer.class);
        var reader = register(false, a);
        var author = register(false);
        var admin = register(true);
        String auth = "Authorization";
        int id = 0;
        for (int topic : List.of(a, b)) {
            var result = mvc.perform(post("/api/user/"+author.id+"/category/"+topic+"/posts")
                    .header(auth, author.bearer).param("postTitle", "ReaderTest"+topic).param("content", "Story"))
                    .andExpect(status().isCreated()).andReturn();
            if (topic == a) id = json.readTree(result.getResponse().getContentAsString()).get("postId").asInt();
        }
        String search = "/api/posts/search?keyword=ReaderTest";
        mvc.perform(get(search)).andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get(search).header(auth, reader.bearer)).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/posts").header(auth, reader.bearer))
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].postId").value(id));
        mvc.perform(get("/api/category/"+b+"/posts").header(auth, reader.bearer))
                .andExpect(jsonPath("$.totalElements").value(0));
        String list = "/api/me/saved";
        String item = list+"/"+id;
        mvc.perform(get(list)).andExpect(status().isUnauthorized());
        mvc.perform(put(item)).andExpect(status().isUnauthorized());
        for (int i = 0; i < 2; i++) mvc.perform(put(item).header(auth, reader.bearer)).andExpect(status().isOk());
        mvc.perform(get(item).header(auth, reader.bearer)).andExpect(content().string("true"));
        mvc.perform(get(list).header(auth, admin.bearer)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(delete(item).header(auth, author.bearer)).andExpect(status().isOk());
        String profile = "/api/users/"+reader.id;
        mvc.perform(put(profile).header(auth, reader.bearer).contentType("application/json")
                .content(json.writeValueAsString(Map.of("name","Alice","categoryIds",List.of(b)))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoryIds[0]").value(b));
        mvc.perform(get(search).header(auth, reader.bearer)).andExpect(jsonPath("$.content[0].postTitle").value("ReaderTest"+b));
        mvc.perform(get(list).header(auth, reader.bearer)).andExpect(jsonPath("$.totalElements").value(1));
        db.update("update post set visibility='PRIVATE' where post_id=?", id);
        mvc.perform(get(list).header(auth, reader.bearer)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(put(item).header(auth, reader.bearer)).andExpect(status().isNotFound());
        mvc.perform(put(item).header(auth, author.bearer)).andExpect(status().isOk());
        mvc.perform(get(list).header(auth, author.bearer)).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(delete(item).header(auth, reader.bearer)).andExpect(status().isOk());
        mvc.perform(get(item).header(auth, reader.bearer)).andExpect(content().string("false"));
    }

    @Autowired com.blogapp.services.PublicationHistory history;

    @Autowired com.blogapp.services.CoverWorker worker;

    @Test void discoveryFiltersVisibilityAndReusesSearchEmbeddingForChat() throws Exception {
        int cat=db.queryForObject("insert into categories(title) values ('Discovery') returning category_id",Integer.class);
        int alt=db.queryForObject("insert into categories(title) values ('Alternate') returning category_id",Integer.class);
        var owner=register(false);
        var reader=register(false,cat);
        var admin=register(true);
        String root="/api/discovery/";
        String auth="Authorization";
        int id=0;
        for (String title:List.of("VectorStory","noise","OtherTopic","HiddenStory")) {
            int topic=title.equals("OtherTopic") ? alt : cat;
            var result=mvc.perform(post("/api/user/"+owner.id+"/category/"+topic+"/posts").header(auth,owner.bearer)
                    .param("postTitle",title).param("content",title.equals("VectorStory") ?
                            "noise ".repeat(266)+"and glacier" : "glacier").param("status",title.equals("HiddenStory")?"DRAFT":"PUBLISHED"))
                    .andExpect(status().isCreated()).andReturn();
            int postId=json.readTree(result.getResponse().getContentAsString()).get("postId").asInt();
            String url=root+"articles/"+postId+"/index";
            String payload=json.writeValueAsString(Map.of("requestId",UUID.randomUUID(),"consent",true));
            if (title.equals("VectorStory")) {
                id=postId;
                mvc.perform(post(url).header(auth,reader.bearer).contentType("application/json").content(payload))
                        .andExpect(status().isForbidden());
            }
            if (!title.equals("OtherTopic")) {
                mvc.perform(post(url).header(auth,title.equals("noise")?admin.bearer:owner.bearer)
                        .contentType("application/json").content(payload))
                        .andExpect(status().is(title.equals("HiddenStory")?404:204));
            }
        }
        mvc.perform(get(root+"articles/"+id+"/related")).andExpect(status().isUnauthorized());
        mvc.perform(get(root+"articles/"+id+"/related").header(auth,reader.bearer))
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].postTitle").value("noise"));
        mvc.perform(get(root+"recommendations")).andExpect(status().isUnauthorized());
        mvc.perform(get(root+"recommendations").header(auth,reader.bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(post(root+"search").header(auth,reader.bearer).contentType("application/json")
                .content(json.writeValueAsString(Map.of("query","glaciers"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        String request=json.writeValueAsString(Map.of("requestId",UUID.randomUUID(),"consent",true,
                "semantic",true,"answerId",UUID.randomUUID(),"query","iceberg"));
        mvc.perform(post(root+"search").header(auth,reader.bearer).contentType("application/json")
                .content(request.replace("\"consent\":true","\"consent\":false"))).andExpect(status().isBadRequest());
        mvc.perform(post(root+"search").header(auth,reader.bearer).contentType("application/json").content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].postId").value(id));
        mvc.perform(post(root+"ask").header(auth,reader.bearer).contentType("application/json").content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("Explanation [1]"))
                .andExpect(jsonPath("$.sources[0].postId").value(id));
        var chatReader=register(false,cat);
        for (String follow : List.of("follow-up example","invalid citation")) {
            String question=json.writeValueAsString(Map.of("query","glacier","consent",true,
                    "answerId",UUID.randomUUID(),"followUps",List.of(follow)));
            var reply=mvc.perform(post(root+"ask").header(auth,chatReader.bearer)
                    .contentType("application/json").content(question));
            if (follow.startsWith("invalid")) reply.andExpect(status().isBadGateway());
            else reply.andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("Follow-up answer [1]"));
        }
        db.update("update post set visibility='PRIVATE' where post_id=?",id);
        mvc.perform(post(root+"ask").header(auth,reader.bearer).contentType("application/json").content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sources").isEmpty());
        db.update("update post set visibility='PUBLIC',row_version=row_version+1 where post_id=?",id);
        mvc.perform(post(root+"search").header(auth,reader.bearer).contentType("application/json").content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(put("/api/me/saved/"+id).header(auth,reader.bearer)).andExpect(status().isOk());
        mvc.perform(get(root+"recommendations").header(auth,reader.bearer))
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].postTitle").value("noise"));
    }

    @Test void coverPreviewRequiresSeparateAcceptance() throws Exception {
        var owner=register(false);
        var admin=register(true);
        var other=register(false);
        int cat=db.queryForObject("insert into categories(title) values ('Covers') returning category_id",Integer.class);
        String auth="Authorization";
        var result=mvc.perform(post("/api/user/"+owner.id+"/category/"+cat+"/posts").header(auth,owner.bearer)
                .param("postTitle","Cover").param("content","Draft").param("status","DRAFT"))
                .andExpect(status().isCreated()).andReturn();
        int id=json.readTree(result.getResponse().getContentAsString()).get("postId").asInt();
        String url="/api/ai/covers/"+id;
        UUID key=UUID.randomUUID();
        String request=json.writeValueAsString(Map.of("requestId",key,"consent",true,"brief","Mountains","includeArticle",true));
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(post(url).header(auth,other.bearer).contentType("application/json").content(request))
                .andExpect(status().isForbidden());
        for (int i=0;i<2;i++) mvc.perform(post(url).header(auth,owner.bearer).contentType("application/json")
                .content(request)).andExpect(status().isAccepted()).andExpect(jsonPath("$.state").value("QUEUED"));
        worker.process();
        String preview=url+"/"+key+"/preview";
        mvc.perform(get(preview).header(auth,admin.bearer)).andExpect(status().isNotFound());
        mvc.perform(get(preview).header(auth,owner.bearer)).andExpect(status().isOk()).andExpect(content().contentType("image/png"));
        mvc.perform(get("/api/posts/"+id).header(auth,owner.bearer)).andExpect(jsonPath("$.imageName").value("default.png"));
        mvc.perform(post(url+"/"+key+"/attach").header(auth,owner.bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.imageName").value(org.hamcrest.Matchers.not("default.png")));
        mvc.perform(get(preview).header(auth,owner.bearer)).andExpect(status().isNotFound());
        mvc.perform(post(url).header(auth,owner.bearer).contentType("application/json")
                .content(request.replace(key.toString(),UUID.randomUUID().toString()))).andExpect(status().isAccepted());
        db.update("update cover_jobs set expires_at=now() where post_id=?",id);
        worker.process();
        mvc.perform(get(url).header(auth,owner.bearer)).andExpect(jsonPath("$[0].state").value("EXPIRED"));
    }

    @Test void schedulingAndRevisionOwnership() throws Exception {
        var owner = register(false);
        var admin = register(true);
        var other = register(false);
        String auth = "Authorization";
        int cat = db.queryForObject("insert into categories(title) values ('Schedule') returning category_id", Integer.class);
        String create = "/api/publication/user/"+owner.id+"/category/"+cat+"/posts";
        var result = mvc.perform(multipart(create).header(auth,owner.bearer)
                .param("status","DRAFT").param("visibility","PUBLIC").param("postTitle","Upcoming")
                .param("content","Original").param("publishAt", java.time.Instant.now().plusSeconds(3600).toString()))
                .andExpect(status().isCreated()).andReturn();
        int id = json.readTree(result.getResponse().getContentAsString()).get("postId").asInt();
        String article = "/api/posts/"+id;
        String path = "/api/publication/posts/"+id;
        String log = path+"/revisions";
        history.publishDue();
        mvc.perform(get(article)).andExpect(status().isNotFound());
        db.update("update post set publish_at=now()-interval '1 minute' where post_id=?",id);
        history.publishDue();
        mvc.perform(get(article)).andExpect(status().isOk()).andExpect(jsonPath("$.rowVersion").value(1));
        String change = json.writeValueAsString(Map.of("rowVersion",1,"postTitle","Upcoming","content","New"));
        mvc.perform(put(path).header(auth,owner.bearer).contentType("application/json").content(change))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rowVersion").value(2));
        mvc.perform(put(path).header(auth,owner.bearer).contentType("application/json").content(change))
                .andExpect(status().isConflict());
        mvc.perform(get(log)).andExpect(status().isUnauthorized());
        mvc.perform(get(log).header(auth,other.bearer)).andExpect(status().isForbidden());
        for (var actor : List.of(owner,admin)) {
            mvc.perform(get(log).header(auth,actor.bearer)).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].content").value("Original"));
        }
        mvc.perform(delete("/api/categories/"+cat).header(auth,admin.bearer)).andExpect(status().isConflict());
        mvc.perform(get(article)).andExpect(jsonPath("$.content").value("New"));
    }

    @Test void publicationAccess() throws Exception {
        var owner = register(false);
        var other = register(false);
        var admin = register(true);
        int category = db.queryForObject("insert into categories(title) values ('Drafts') returning category_id", Integer.class);
        String create = "/api/publication/user/" + owner.id + "/category/" + category + "/posts";
        mvc.perform(post(create).header("Authorization", owner.bearer).param("status", "INVALID")
                .param("postTitle", "HiddenTest").param("content", "Text")).andExpect(status().isBadRequest());
        var bytes = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2, 2, 1), "png", bytes);
        var result = mvc.perform(multipart(create).file(new MockMultipartFile("image","a.png","image/png",bytes.toByteArray()))
                .header("Authorization", owner.bearer).param("status","DRAFT")
                .param("postTitle","HiddenTest").param("content","Text")).andExpect(status().isCreated()).andReturn();
        var dto = json.readTree(result.getResponse().getContentAsString());
        String path = "/api/posts/" + dto.get("postId").asInt();
        String slug = "/api/posts/slug/" + dto.get("slug").asText();
        String image = "/api/posts/images/" + dto.get("imageName").asText();
        for (String url : java.util.List.of(path, slug, image, path + "/comments")) {
            mvc.perform(get(url)).andExpect(status().isNotFound());
            mvc.perform(get(url).header("Authorization", other.bearer)).andExpect(status().isNotFound());
            mvc.perform(get(url).header("Authorization", owner.bearer)).andExpect(status().isOk());
            mvc.perform(get(url).header("Authorization", admin.bearer)).andExpect(status().isOk());
        }
        mvc.perform(post(path+"/comments").header("Authorization", other.bearer).contentType("application/json")
                .content("{\"content\":\"Hi\"}")).andExpect(status().isNotFound());
        mvc.perform(get("/api/posts/search?keyword=HiddenTest")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/category/"+category+"/posts")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/posts")).andExpect(jsonPath("$.content[?(@.postTitle == 'HiddenTest')]").isEmpty());
        String mine = "/api/user/"+owner.id+"/posts";
        mvc.perform(get(mine).header("Authorization",other.bearer)).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(mine).header("Authorization",owner.bearer)).andExpect(jsonPath("$[0].status").value("DRAFT"));
        for (String visibility : java.util.List.of("PRIVATE","PUBLIC")) {
            mvc.perform(put("/api/publication/posts/"+dto.get("postId").asInt()).header("Authorization",owner.bearer)
                    .contentType("application/json").content(json.writeValueAsString(java.util.Map.of(
                            "postTitle","Renamed","content","Text","status","PUBLISHED","visibility",visibility))))
                    .andExpect(status().isOk());
            mvc.perform(get(slug)).andExpect(visibility.equals("PUBLIC") ? status().isOk() : status().isNotFound());
        }
        mvc.perform(delete(path).header("Authorization",owner.bearer)).andExpect(status().isOk());
    }
    @Test void contentOwnershipAndMedia() throws Exception {
        var admin = register(true);
        var author = register(false);
        var other = register(false);
        mvc.perform(get("/api/dashboard").header("Authorization", admin.bearer)).andExpect(status().isOk());
        int category = db.queryForObject("insert into categories(title) values ('Java') returning category_id", Integer.class);
        var created = mvc.perform(post("/api/user/" + author.id + "/category/" + category + "/posts")
                .header("Authorization", author.bearer).param("postTitle", "Java").param("content", "Hello"))
                .andExpect(status().isCreated()).andReturn();
        int id = json.readTree(created.getResponse().getContentAsString()).get("postId").asInt();
        mvc.perform(delete("/api/posts/" + id).header("Authorization", other.bearer)).andExpect(status().isForbidden());
        var comment = mvc.perform(post("/api/posts/" + id + "/comments").header("Authorization", author.bearer)
                .contentType("application/json").content("{\"content\":\"Hello\"}")).andExpect(status().isCreated()).andReturn();
        int commentId = json.readTree(comment.getResponse().getContentAsString()).get("id").asInt();
        mvc.perform(delete("/api/comment/" + commentId).header("Authorization", other.bearer)).andExpect(status().isForbidden());
        mvc.perform(get("/api/posts/" + id)).andExpect(jsonPath("$.comments[0].username").value("Alice"));
        mvc.perform(get("/api/posts")).andExpect(status().isOk()).andExpect(jsonPath("$.lastpage").exists());
        mvc.perform(get("/api/posts/search").param("keyword", "Java")).andExpect(status().isOk());
        mvc.perform(put("/api/posts/" + id).header("Authorization", other.bearer)
                .contentType("application/json").content("{\"postTitle\":\"Other\",\"content\":\"Body\"}"))
                .andExpect(status().isForbidden());
        String url = "/api/posts/image/upload/" + id;
        mvc.perform(multipart(url).file(new MockMultipartFile("image", "bad.png", "image/png", new byte[]{1}))
                .header("Authorization", author.bearer)).andExpect(status().isBadRequest());
        var bytes = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2, 2, 1), "png", bytes);
        var image = new MockMultipartFile("image", "a.png", "image/png", bytes.toByteArray());
        mvc.perform(multipart(url).file(image).header("Authorization", other.bearer)).andExpect(status().isForbidden());
        mvc.perform(multipart(url).file(image).header("Authorization", author.bearer)).andExpect(status().isOk());
        String path = "/api/posts/images/" + db.queryForObject("select image_name from post where post_id=?", String.class, id);
        mvc.perform(get(path)).andExpect(status().isOk());
        mvc.perform(multipart(url).file(image).header("Authorization", author.bearer)).andExpect(status().isOk());
        mvc.perform(get(path)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/posts/" + id).header("Authorization", admin.bearer)).andExpect(status().isOk());
    }
}
