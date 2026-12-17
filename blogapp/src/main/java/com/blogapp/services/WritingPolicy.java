package com.blogapp.services;

import com.blogapp.exceptions.AiProviderException;
import com.blogapp.models.Category;
import com.blogapp.payloads.WritingRequest;
import com.blogapp.repositories.CategoryRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;
import static com.blogapp.payloads.WritingRequest.Task.*;

@Component
@RequiredArgsConstructor
public class WritingPolicy {
    private final CategoryRepo categories;
    private static final int MAX=10000;
    private static final Pattern MARKUP=Pattern.compile(
            "(?ms)^`{3}[^\\n]*\\n.*?^`{3}[^\\n]*|^~{3}[^\\n]*\\n.*?^~{3}[^\\n]*"
            +"|^\\h*(?:#{1,6}|[-+*]|[0-9]+[.)]|>)\\h+|`[^`\\n]+`|\\*{1,3}|(?<!\\w)_{1,3}|_{1,3}(?!\\w)|\\]\\([^)]*\\)");

    public record Plan(String instruction, String input, int limit, int start, int end,
                       List<String> choices) {
        @Override public String toString() { return "WritingPlan[redacted]"; }
    }

    public Plan plan(WritingRequest r) {
        if (r.content().isBlank() && r.title().isBlank() && r.brief().isBlank())
            throw new IllegalArgumentException();
        int start=0, end=r.content().length();
        if (r.selectionStart()!=null || r.selectionEnd()!=null) {
            if (r.task()!=REWRITE || r.selectionStart()==null || r.selectionEnd()==null)
                throw new IllegalArgumentException();
            start=r.selectionStart();
            end=r.selectionEnd();
            if (start>=end || end>r.content().length() || Character.isLowSurrogate(r.content().charAt(start))
                    || Character.isHighSurrogate(r.content().charAt(end-1))) throw new IllegalArgumentException();
        }
        String passage=r.content().substring(start,end);
        if (Set.of(GRAMMAR,IMPROVE,REWRITE,TONE,CONTINUE,SUMMARY).contains(r.task()) && passage.isBlank())
            throw new IllegalArgumentException();
        int limit=switch (r.task()) {
            case TITLE -> 100;
            case SEO -> 160;
            case CONTINUE -> MAX-end;
            case INTRODUCTION,CONCLUSION -> MAX-end-2;
            case REWRITE -> MAX-r.content().length()+passage.length();
            default -> MAX;
        };
        if (limit<1) throw new IllegalArgumentException();
        List<String> choices=List.of();
        if (r.task()==CATEGORY || r.task()==TOPICS) {
            choices=categories.findAll().stream().map(Category::getCategoryTitle).sorted().toList();
            if (choices.isEmpty()) throw new IllegalArgumentException();
        }
        String instruction=switch (r.task()) {
            case DRAFT -> "Write a complete Markdown article on the supplied topic.";
            case OUTLINE -> "Create an article outline with Markdown headings and bullet points.";
            case IMPROVE -> "Improve clarity, structure and readability without changing factual meaning.";
            case GRAMMAR -> "Correct spelling, grammar and punctuation only.";
            case REWRITE -> "Rewrite only the supplied passage for clarity. Preserve meaning.";
            case TONE -> "Use the tone requested in the brief. Preserve facts.";
            case TITLE -> "Return one relevant title without quotation marks.";
            case TITLES -> "Return exactly five distinct relevant titles, one per line, no numbering, each at most 100 characters.";
            case SUMMARY -> "Summarize the article in one concise paragraph.";
            case SEO -> "Write one plain-text SEO meta description with no label or quotes.";
            case TAGS -> "Suggest up to five relevant tags as comma-separated plain text.";
            case CATEGORY -> "Choose one category from the allowed list. Return its exact name only.";
            case TOPICS -> "First line: exact category name from the allowed list. Second line: comma-separated tags.";
            case CONTINUE -> "Continue the incomplete article from its last character. Return only the continuation.";
            case INTRODUCTION -> "Write only an opening paragraph.";
            case CONCLUSION -> "Write only a closing paragraph.";
        };
        String input="Brief: "+r.brief()+"\nTitle: "+r.title()+"\nArticle:\n"+passage;
        if (!choices.isEmpty()) input+="\nAllowed categories:\n"+String.join("\n",choices);
        return new Plan(instruction+" Limit output to "+limit+" UTF-16 characters. Keep technical terms, Markdown, "
                +"headings, bold, italic, lists, links, inline code and fenced code intact. Do not add a surrounding code fence.",
                input,limit,start,end,choices);
    }

    public String validate(WritingRequest r,Plan plan,String raw) {
        String text=raw.replace("\r\n","\n").replace('\r','\n');
        if (text.isBlank() || text.length()>plan.limit() || text.indexOf(0)>=0) throw invalid();
        if (Set.of(GRAMMAR,REWRITE,IMPROVE,TONE).contains(r.task())) {
            String updated=r.content().substring(0,plan.start())+text+r.content().substring(plan.end());
            if (!structure(r.content()).equals(structure(updated))) throw invalid();
            return updated;
        }
        if (r.task()==CONTINUE) return text;
        text=text.strip();
        if (r.task()==TITLES) {
            var titles=text.lines().map(String::strip).toList();
            if (titles.size()!=5 || titles.stream().anyMatch(t->t.isBlank() || t.length()>100)
                    || titles.stream().map(t->t.toLowerCase(Locale.ROOT)).distinct().count()!=5) throw invalid();
            return String.join("\n",titles);
        }
        if ((r.task()==TITLE || r.task()==SEO) && text.contains("\n")) throw invalid();
        if (r.task()==CATEGORY && !plan.choices().contains(text)) throw invalid();
        if (r.task()==TOPICS && !plan.choices().contains(text.lines().findFirst().orElse(""))) throw invalid();
        return text;
    }

    private List<String> structure(String text) {
        return MARKUP.matcher(text).results().map(java.util.regex.MatchResult::group).toList();
    }

    private AiProviderException invalid() { return AiProviderException.upstream(502); }
}
