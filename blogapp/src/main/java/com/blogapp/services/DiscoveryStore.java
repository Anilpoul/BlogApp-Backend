package com.blogapp.services;

import com.blogapp.security.Ownership;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly=true)
public class DiscoveryStore {
    private final NamedParameterJdbcTemplate db;
    private static final String VISIBLE = """
            p.status='PUBLISHED' and p.visibility='PUBLIC'
            and (not exists(select 1 from reader_categories where user_id=:reader)
                 or exists(select 1 from reader_categories where user_id=:reader and category_id=p.category_id))
            """;
    private static final String FIELDS = """
            p.post_id,p.row_version,p.post_title,p.slug,coalesce(p.post_content,'') as body
            """;

    public record Source(int postId,long version,String postTitle,String slug,String excerpt) {
        @Override public String toString() { return "Source["+postId+"]"; }
    }

    public record Article(int id, long version, String title, String body, Integer owner) {
        @Override public String toString() { return "Article["+id+"]"; }
    }

    private Article editable(int id, boolean lock) {
        var article=db.query("select "+FIELDS+",p.user_id from post p where p.post_id=:id "
                +"and p.status='PUBLISHED' and p.visibility='PUBLIC'"+(lock ? " for update" : ""),
                Map.of("id",id),(r,n)->new Article(id,r.getLong("row_version"),r.getString("post_title"),
                        r.getString("body"),r.getObject("user_id",Integer.class))).stream().findFirst()
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        Ownership.requireOwnerOrAdmin(article.owner());
        return article;
    }

    public Article forIndexing(int id) {
        return editable(id,false);
    }

    @Transactional
    public void store(Article article,String model,float[][] vectors) {
        if (!article.equals(editable(article.id(),true))) throw new ResponseStatusException(HttpStatus.CONFLICT);
        var jdbc=db.getJdbcTemplate();
        jdbc.update("delete from article_embeddings where post_id=?",article.id());
        for (int i=0;i<vectors.length;i++) {
            jdbc.update("""
                    insert into article_embeddings(post_id,post_version,model,part,embedding)
                    values (?,?,?,?,cast(? as real[]))
                    """,article.id(),article.version(),model,i,literal(vectors[i]));
        }
    }

    private String literal(float[] values) {
        return Arrays.toString(values).replace('[','{').replace(']','}');
    }

    // PostgreSQL substring offsets count Unicode code points.
    private static final int CHUNK=1600;
    static List<String> chunks(Article article) {
        List<String> result=new ArrayList<>();
        String body=article.body();
        int offset=0;
        do {
            int end=body.offsetByCodePoints(offset,Math.min(CHUNK,body.codePointCount(offset,body.length())));
            result.add(article.title()+"\n"+body.substring(offset,end));
            offset=end;
        } while (offset<body.length());
        return result;
    }

    private List<Source> sources(String sql,Map<String,?> params) {
        return db.query(sql,params,(r,n)->new Source(r.getInt("post_id"),r.getLong("row_version"),
                r.getString("post_title"),r.getString("slug"),r.getString("excerpt")));
    }

    public List<Source> search(String query,float[] vector,String model) {
        var params=new HashMap<String,Object>();
        params.put("reader",Ownership.current().getId());
        params.put("query",query);
        params.put("chunk",CHUNK);
        String semantic="";
        if (vector!=null) {
            params.put("model",model);
            params.put("vec",literal(vector));
            boolean extension=Boolean.TRUE.equals(db.getJdbcTemplate().queryForObject(
                    "select exists(select 1 from pg_extension where extname='vector') and to_regtype('vector') is not null",
                    Boolean.class));
            String score=extension
                    ? "1 - (cast(e.embedding as vector) <=> cast(cast(:vec as real[]) as vector))"
                    : "(select sum(x*y) from unnest(e.embedding,cast(:vec as real[])) as d(x,y))";
            semantic="""
                    union all
                    select p.post_id, e.part, case when cardinality(e.embedding)=cardinality(cast(:vec as real[]))
                        then %s else 0 end as score
                    from eligible p join article_embeddings e on e.post_id=p.post_id
                    and e.post_version=p.row_version and e.model=:model
                    """.formatted(score);
        }
        String sql="""
                with eligible as not materialized (select %s from post p where %s),
                terms as (select cast(replace(cast(plainto_tsquery('english',:query) as text),' & ',' | ') as tsquery) as q),
                matches as (
                    select p.post_id,-1 as part,0.5+ts_rank_cd(doc,q,32) as score
                    from eligible p cross join terms
                    cross join lateral (select to_tsvector('english',p.post_title || ' ' || p.body) as doc) t
                    where doc @@ q
                    %s
                ),
                best as (
                    select distinct on (post_id) post_id,part,score from matches
                    where score>=0.35 order by post_id,score desc,part
                )
                select p.*,case when b.part<0 then
                    ts_headline('english',p.body,q,'StartSel=[, StopSel=], MaxWords=100, MinWords=20')
                    else substring(p.body from b.part*:chunk+1 for :chunk) end as excerpt
                from best b join eligible p using(post_id) cross join terms
                order by b.score desc,p.post_id desc limit 10
                """.formatted(FIELDS,VISIBLE,semantic);
        return sources(sql,params);
    }

    public List<Source> related(int id) {
        String sql="""
                with original as (select post_id,category_id,user_id,post_title from post
                    where post_id=:id and status='PUBLISHED' and visibility='PUBLIC')
                select %s,left(p.post_content,300) as excerpt
                from post p cross join original o
                where p.post_id<>o.post_id and %s and
                    (p.category_id=o.category_id or p.user_id=o.user_id)
                order by (p.category_id=o.category_id) desc nulls last,
                    ts_rank(to_tsvector('english',p.post_title),plainto_tsquery('english',o.post_title)) desc,
                    p.post_id desc limit 4
                """.formatted(FIELDS,VISIBLE);
        return sources(sql,Map.of("reader",Ownership.current().getId(),"id",id));
    }

    public List<Source> recommend() {
        return sources("""
                with favorites as (
                    select p.category_id,p.user_id from saved_posts s join post p on p.post_id=s.post_id
                    where s.user_id=:reader and %s
                )
                select %s,left(p.post_content,300) as excerpt
                from post p where %s and p.user_id is distinct from :reader
                and not exists(select 1 from saved_posts s where s.user_id=:reader and s.post_id=p.post_id)
                order by (select count(*) from favorites f where f.category_id=p.category_id) desc,
                         (select count(*) from favorites f where f.user_id=p.user_id) desc,
                         p.creation_date desc nulls last,p.post_id desc limit 8
                """.formatted(VISIBLE,FIELDS,VISIBLE),Map.of("reader",Ownership.current().getId()));
    }

    public void verify(List<Source> sources) {
        for (var source:sources) {
            Boolean accessible=db.queryForObject("select exists(select 1 from post p where p.post_id=:id "
                    +"and p.row_version=:version and "+VISIBLE+")",Map.of("reader",Ownership.current().getId(),
                    "id",source.postId(),"version",source.version()),Boolean.class);
            if (!Boolean.TRUE.equals(accessible)) throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
