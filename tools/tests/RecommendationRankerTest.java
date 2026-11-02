import com.farika.soundflow.RecommendationRanker;import java.util.*;
public class RecommendationRankerTest {
 static int n;static void check(boolean b){n++;if(!b)throw new AssertionError("Case "+n);}
 public static void main(String[] args){
  check(RecommendationRanker.rank(Collections.emptyList(),60,"mix").isEmpty());
  List<RecommendationRanker.Item> a=new ArrayList<>();a.add(new RecommendationRanker.Item("x","A",1,false));a.add(new RecommendationRanker.Item("x","A",9,false));a.add(new RecommendationRanker.Item("","B",100,false));check(RecommendationRanker.rank(a,60,"mix").equals(Arrays.asList("x")));
  a.clear();for(int i=0;i<20;i++){a.add(new RecommendationRanker.Item("k"+i,"K"+i,1,true));a.add(new RecommendationRanker.Item("n"+i,"N"+i,1,false));}
  List<String> discover=RecommendationRanker.rank(a,16,"discover"), familiar=RecommendationRanker.rank(a,16,"familiar"), mix=RecommendationRanker.rank(a,16,"mix");
  check(discover.size()==16);check(new HashSet<>(discover).size()==16);check(familiar.stream().filter(s->s.startsWith("k")).count()>discover.stream().filter(s->s.startsWith("k")).count());check(mix.stream().filter(s->s.startsWith("k")).count()>discover.stream().filter(s->s.startsWith("k")).count());check(familiar.stream().filter(s->s.startsWith("k")).count()>mix.stream().filter(s->s.startsWith("k")).count());
  a.clear();a.add(new RecommendationRanker.Item("1","Same",5,false));a.add(new RecommendationRanker.Item("2","Same",4.9,false));a.add(new RecommendationRanker.Item("3","Other",4.8,false));List<String> diversity=RecommendationRanker.rank(a,3,"discover");check(diversity.get(0).equals("1"));check(diversity.get(1).equals("3"));check(RecommendationRanker.rank(a,0,"mix").isEmpty());
  a.clear();a.add(new RecommendationRanker.Item("good","A",5,false));a.add(new RecommendationRanker.Item("skipped","B",-7,false));check(RecommendationRanker.rank(a,1,"discover").get(0).equals("good"));
  a.clear();a.add(new RecommendationRanker.Item("known","A",100,true));a.add(new RecommendationRanker.Item("new","B",1,false));check(RecommendationRanker.rank(a,60,"new_only").equals(Arrays.asList("new")));a.remove(1);check(RecommendationRanker.rank(a,60,"new_only").isEmpty());
  System.out.println("RecommendationRanker: "+n+" checks passed; synthetic data only");
 }
}
