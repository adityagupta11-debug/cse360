package testingAutomation;
import database.Database;
import entityClasses.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.List;
/** Explicit, isolated TP3 demo fixture. Never seeds Team53 or changes existing passwords.
 * The sample text is demo data, not a claimed AI response or historical meeting evidence.
 * @author Kanish Garg */
public final class Tp3DemoData {
  private Tp3DemoData(){}
  public static void main(String[] args)throws Exception{
    Files.createDirectories(Path.of("data"));Database db=new Database("jdbc:h2:./data/TP3Demo");db.connectToDatabase();
    try{
      for(String name:new String[]{"alice","bob","viewer","curator"})if(!db.doesUserExist(name))db.register(new User(name,"DemoPass1!",name,"","Demo","",name+"@example.test",false,name.equals("alice")||name.equals("bob"),name.equals("viewer"),name.equals("curator")));
      int first=add(db,"alice","JavaFX launch configuration","Tools and Setup","The team could not start the JavaFX application in Eclipse.","Configure the module path before running the JavaFX application.");
      add(db,"bob","Resolve merge conflicts early","Teamwork","Two members changed the same file before the deadline.","Review shared changes and merge them before the final recording.");
      login(db,"alice");if(db.getExperiences(first).isEmpty())db.addExperience(first,new LessonExperience(first,"Verified the launch configuration","Checked the module path and launched the application",new BigDecimal("2.5"),List.of(new LessonExperience.Effort("Kanish Garg",new BigDecimal("1.5")),new LessonExperience.Effort("Joshua Luther",new BigDecimal("1")))));
      StatisticsDemoData.seed(db,first); // A.G. (545): TP3 Statistics demonstration data
      login(db,"curator");db.setCuratorData(first,"Private instructional note: must not appear to Viewer.","startup modulepath launch setup");
      System.out.println("Isolated TP3 demo ready. Viewer: viewer; Curator: curator. Demo-only password: DemoPass1!");
    }finally{db.closeConnection();}
  }
  private static void login(Database db,String name){if(!db.authenticateSession(name,"DemoPass1!"))throw new IllegalStateException("Demo account credentials changed; no existing account was overwritten.");}
  private static int add(Database db,String owner,String title,String category,String situation,String text){login(db,owner);for(var old:db.getLessonsByOwner(owner).getLessons())if(old.getTitle().equals(title))return old.getLessonId();var l=new LessonsLearned(owner,title,category,situation,text);if(db.addLesson(l)!=Database.LessonResult.SUCCESS)throw new IllegalStateException("Unable to seed lesson.");return l.getLessonId();}
}
