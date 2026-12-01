import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.*;
import com.change_vision.jude.api.inf.model.*;
import com.change_vision.jude.api.inf.presentation.*;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
import java.awt.geom.Point2D;
import java.util.*;

/** Builds the editable Viewer and refinement design in Astah UML. */
public class BuildKanishDesign {
  static ProjectAccessor project;
  static BasicModelEditor model;
  static IPackage root;
  static Map<String, IClass> classes = new LinkedHashMap<>();

  static String wrap(String text) {
    StringBuilder b = new StringBuilder();
    int col = 0;
    for (String word : text.split(" ")) {
      if (col + word.length() > 100) {
        b.append('\n');
        col = 0;
      }
      b.append(word).append(' ');
      col += word.length() + 1;
    }
    return b.toString().trim();
  }

  static Point2D pt(double x, double y) {
    return new Point2D.Double(x, y);
  }

  static IClass cls(String name, String stereotype, String... members) throws Exception {
    IClass c = classes.get(name);
    if (!stereotype.isBlank() && !stereotype.equals("interface")) c.addStereotype(stereotype);
    for (String member : members) {
      String[] p = member.split("\\|", 3);
      if (p[0].equals("a")) {
        var a = model.createAttribute(c, p[1], p[2]);
        a.setVisibility("private");
      } else {
        String[] signature = p[1].split("\\(", 2);
        var op = model.createOperation(c, signature[0], p[2]);
        op.setVisibility(
            name.equals("Tp3LessonServices")
                    || (name.equals("ViewRefinement") && !signature[0].equals("display"))
                ? "package"
                : "public");
        if (signature.length > 1) {
          String params = signature[1].replace(")", "");
          if (!params.isBlank())
            for (String param : params.split(",")) {
              String[] kv = param.trim().split(":", 2);
              model.createParameter(op, kv[0], kv[1]);
            }
        }
      }
    }
    classes.put(name, c);
    return c;
  }

  static void classes() throws Exception {
    classes.put("ViewViewerHome", model.createClass(root, "ViewViewerHome"));
    classes.put("ControllerViewerHome", model.createClass(root, "ControllerViewerHome"));
    classes.put("ModelViewerHome", model.createClass(root, "ModelViewerHome"));
    classes.put("ViewViewerLesson", model.createClass(root, "ViewViewerLesson"));
    classes.put("ControllerViewerLesson", model.createClass(root, "ControllerViewerLesson"));
    classes.put("ModelViewerLesson", model.createClass(root, "ModelViewerLesson"));
    classes.put("Database", model.createClass(root, "Database"));
    classes.put("Tp3LessonServices", model.createClass(root, "Tp3LessonServices"));
    classes.put("ViewerLesson", model.createClass(root, "ViewerLesson"));
    classes.put("ViewRefinement", model.createClass(root, "ViewRefinement"));
    classes.put("ControllerRefinement", model.createClass(root, "ControllerRefinement"));
    classes.put("ModelRefinement", model.createClass(root, "ModelRefinement"));
    classes.put("RefinementProvider", model.createInterface(root, "RefinementProvider"));
    classes.put("OllamaRefinementProvider", model.createClass(root, "OllamaRefinementProvider"));
    classes.put("RefinementPrompt", model.createClass(root, "RefinementPrompt"));
    classes.put("RefinementContent", model.createClass(root, "RefinementContent"));
    classes.put("RefinementProposal", model.createClass(root, "RefinementProposal"));
    classes.put("Request", model.createClass(root, "Request"));
    cls(
        "ViewViewerHome",
        "view",
        "a|search|TextField",
        "a|lessons|List<ViewerLesson>",
        "o|display(stage:Stage,user:User,query:String)|void");
    cls(
        "ControllerViewerHome",
        "controller",
        "a|model|ModelViewerHome",
        "a|view|ViewViewerHome",
        "o|search()|void",
        "o|open()|void");
    cls(
        "ModelViewerHome",
        "model",
        "a|database|Database",
        "o|search(query:String)|List<ViewerLesson>");
    cls(
        "ViewViewerLesson",
        "view",
        "a|statistics|Label",
        "a|title|TextArea",
        "o|display(stage:Stage,user:User,id:int,query:String)|void");
    cls(
        "ControllerViewerLesson",
        "controller",
        "a|model|ModelViewerLesson",
        "a|view|ViewViewerLesson",
        "o|load(id:int)|void");
    cls("ModelViewerLesson", "model", "a|database|Database", "o|load(id:int)|ViewerLesson");
    cls(
        "Database",
        "facade",
        "o|searchViewerLessons(query:String)|List<ViewerLesson>",
        "o|getViewerLesson(id:int)|ViewerLesson",
        "o|getRefinementContent(id:int)|RefinementContent",
        "o|reviewRefinement(id:String,apply:boolean)|void");
    cls(
        "Tp3LessonServices",
        "persistence",
        "a|connection|Connection",
        "a|session|Supplier<Integer>",
        "o|viewerLessons(query:String)|List<ViewerLesson>",
        "o|core(id:int)|RefinementContent",
        "o|propose(id:int,actor:int,original:RefinementContent,suggested:RefinementContent,source:String)|RefinementProposal",
        "o|review(id:String,apply:boolean)|void");
    cls(
        "ViewerLesson",
        "record",
        "a|id|int",
        "a|title|String",
        "a|category|String",
        "a|situation|String",
        "a|lessonText|String",
        "a|author|String",
        "a|experienceCount|int",
        "a|durationHours|BigDecimal",
        "a|effortHours|BigDecimal");
    cls(
        "ViewRefinement",
        "view",
        "a|lessonId|int",
        "a|original|RefinementContent",
        "o|display(stage:Stage,user:User,id:int)|void",
        "o|candidate()|RefinementContent",
        "o|review(proposal:RefinementProposal)|void");
    cls(
        "ControllerRefinement",
        "controller",
        "a|model|ModelRefinement",
        "a|view|ViewRefinement",
        "a|request|Request",
        "a|pending|RefinementProposal",
        "o|load()|void",
        "o|prompt()|void",
        "o|prepare()|void",
        "o|generate()|void",
        "o|decide(apply:boolean)|void");
    cls(
        "ModelRefinement",
        "model",
        "a|database|Database",
        "o|load(id:int)|Request",
        "o|prepare(request:Request,candidate:RefinementContent,source:String)|RefinementProposal",
        "o|generate(request:Request,provider:RefinementProvider)|RefinementProposal",
        "o|apply(id:String)|void",
        "o|discard(id:String)|void");
    cls(
        "RefinementProvider",
        "interface",
        "o|suggest(original:RefinementContent)|RefinementContent",
        "o|source()|String");
    cls(
        "OllamaRefinementProvider",
        "",
        "a|model|String",
        "a|endpoint|URI",
        "o|suggest(original:RefinementContent)|RefinementContent",
        "o|source()|String");
    cls(
        "RefinementPrompt",
        "utility",
        "o|build(original:RefinementContent)|String",
        "o|parse(value:String,original:RefinementContent)|RefinementContent");
    cls(
        "RefinementContent",
        "record",
        "a|title|String",
        "a|category|String",
        "a|situation|String",
        "a|lessonText|String");
    cls(
        "RefinementProposal",
        "record",
        "a|id|String",
        "a|lessonId|int",
        "a|original|RefinementContent",
        "a|suggested|RefinementContent",
        "a|source|String",
        "a|status|String");
    cls("Request", "record", "a|lessonId|int", "a|curatorId|int", "a|original|RefinementContent");
  }

  static void classDiagram(
      String title,
      String[] names,
      double[][] positions,
      String[][] dependencies,
      String note,
      double noteY)
      throws Exception {
    var e = project.getDiagramEditorFactory().getClassDiagramEditor();
    e.createClassDiagram(root, title);
    var ps = new HashMap<String, INodePresentation>();
    for (int i = 0; i < names.length; i++) {
      var p = e.createNodePresentation(classes.get(names[i]), pt(positions[i][0], positions[i][1]));
      p.setProperty(
          PresentationPropertyConstants.Key.NOTATION_TYPE,
          PresentationPropertyConstants.Value.NOTATION_TYPE_NORMAL);
      p.setLocation(pt(positions[i][0], positions[i][1]));
      p.setWidth(names[i].equals("Tp3LessonServices") ? 430 : 345);
      ps.put(names[i], p);
    }
    for (var d : dependencies) {
      var link =
          d.length > 2 && d[2].equals("realizes")
              ? model.createRealization(classes.get(d[0]), classes.get(d[1]), "")
              : model.createDependency(
                  classes.get(d[1]), classes.get(d[0]), d.length > 2 ? d[2] : "");
      var lp = e.createLinkPresentation(link, ps.get(d[0]), ps.get(d[1]));
    }
    var n = e.createNote(wrap(note), pt(30, noteY));
    n.setWidth(1070);
  }

  static void useCases() throws Exception {
    var um = project.getModelEditorFactory().getUseCaseModelEditor();
    var e = project.getDiagramEditorFactory().getUseCaseDiagramEditor();
    e.createUseCaseDiagram(root, "01 Viewer and refinement use cases");
    var viewer = um.createActor(root, "Viewer");
    var curator = um.createActor(root, "Curator");
    var ai = um.createActor(root, "AI tool");
    var vp = e.createNodePresentation(viewer, pt(40, 130));
    var cp = e.createNodePresentation(curator, pt(40, 470));
    var ap = e.createNodePresentation(ai, pt(850, 470));
    String[] labels = {
      "List all lessons",
      "Search core text and saved terms",
      "Explore a read-only lesson",
      "Request clearer wording",
      "Compare and edit proposed wording",
      "Apply reviewed wording",
      "Discard suggestion"
    };
    IUseCase[] cases = new IUseCase[labels.length];
    INodePresentation[] nodes = new INodePresentation[labels.length];
    for (int i = 0; i < labels.length; i++) {
      cases[i] = um.createUseCase(root, labels[i]);
      nodes[i] =
          e.createNodePresentation(
              cases[i], pt(i < 3 ? 280 : 400, i < 3 ? 50 + i * 100 : 360 + (i - 3) * 110));
      nodes[i].setWidth(310);
      nodes[i].setHeight(60);
      var a = i < 3 ? viewer : curator;
      var p = i < 3 ? vp : cp;
      e.createLinkPresentation(model.createAssociation(a, cases[i], "", "", ""), p, nodes[i]);
    }
    e.createLinkPresentation(model.createAssociation(ai, cases[3], "", "", ""), ap, nodes[3]);
    var n =
        e.createNote(
            "Precondition: signed-in account has the required persisted role.\n"
                + "Viewer receives core fields and numeric totals only. Notes, scores and feedback"
                + " stay private.\n"
                + "AI returns proposed wording; only the Curator's explicit Apply changes the live"
                + " lesson.",
            pt(40, 860));
    n.setWidth(890);
  }

  static void sequence(String name, String[] actors, String[][] steps, String note)
      throws Exception {
    var e = project.getDiagramEditorFactory().getSequenceDiagramEditor();
    e.createSequenceDiagram(root, name);
    var lines = new INodePresentation[actors.length];
    for (int i = 0; i < actors.length; i++) lines[i] = e.createLifeline(actors[i], 60 + i * 250);
    double y = 110;
    for (var step : steps) {
      int a = Integer.parseInt(step[0]), b = Integer.parseInt(step[1]);
      var label = step[2];
      int paren = label.indexOf("(");
      String base = paren < 0 ? label : label.substring(0, paren);
      var m = e.createMessage(base, lines[a], lines[b], y);
      if (paren >= 0)
        ((IMessage) m.getModel()).setArgument(label.substring(paren + 1, label.lastIndexOf(")")));
      y += 70;
    }
    e.createNote(wrap(note), pt(20, y + 30));
  }

  static void states() throws Exception {
    var e = project.getDiagramEditorFactory().getStateMachineDiagramEditor();
    e.createStatemachineDiagram(root, "09 Refinement proposal states");
    var start = e.createInitialPseudostate(null, pt(60, 190));
    var pending = e.createState("PENDING", null, pt(240, 160));
    pending.setWidth(180);
    var applied = e.createState("APPLIED", null, pt(650, 60));
    applied.setWidth(180);
    var discarded = e.createState("DISCARDED", null, pt(650, 330));
    discarded.setWidth(180);
    ((ITransition) e.createTransition(start, pending).getModel())
        .setAction("prepare validated proposal");
    var t = (ITransition) e.createTransition(pending, applied).getModel();
    t.setEvent("Apply");
    t.setGuard("same Curator, unchanged core");
    t.setAction("update lesson and review atomically");
    t = (ITransition) e.createTransition(pending, discarded).getModel();
    t.setEvent("Discard");
    t.setGuard("same Curator");
    t.setAction("record decision; leave lesson unchanged");
    var n =
        e.createNote(
            "Draft form values are not stored proposal states.\n"
                + "Invalid input is rejected before a PENDING proposal exists.\n"
                + "A stale or failed Apply leaves the lesson and proposal unchanged.\n"
                + "APPLIED and DISCARDED are final decisions: repeated review is rejected.\n"
                + "The diagram describes persisted states, not Java enum values.",
            pt(60, 510));
    n.setWidth(820);
  }

  public static void main(String[] args) {
    try {
      run(args);
    } catch (Throwable e) {
      e.printStackTrace();
      System.exit(1);
    }
  }

  public static void run(String[] args) throws Exception {
    project = AstahAPI.getAstahAPI().getProjectAccessor();
    project.create();
    TransactionManager.beginTransaction();
    try {
      model = project.getModelEditorFactory().getBasicModelEditor();
      root = model.createPackage(project.getProject(), "Kanish - Viewer and Refinement");
      root.setDefinition("TP3 KAN-29 and KAN-31. Design of implemented source. December 1, 2026.");
      classes();
      useCases();
      classDiagram(
          "02 Viewer MVC classes",
          new String[] {
            "ViewViewerHome",
            "ControllerViewerHome",
            "ModelViewerHome",
            "ViewViewerLesson",
            "ControllerViewerLesson",
            "ModelViewerLesson",
            "Database",
            "ViewerLesson"
          },
          new double[][] {
            {30, 30}, {440, 30}, {850, 30}, {30, 300}, {440, 300}, {850, 300}, {440, 590}, {30, 590}
          },
          new String[][] {
            {"ControllerViewerHome", "ViewViewerHome", "updates"},
            {"ControllerViewerHome", "ModelViewerHome", "searches"},
            {"ControllerViewerLesson", "ViewViewerLesson", "updates"},
            {"ControllerViewerLesson", "ModelViewerLesson", "loads"},
            {"ModelViewerLesson", "Database", "queries"},
            {"Database", "ViewerLesson", "returns"}
          },
          "One MVC package per window. Controllers map actions to models and render results."
              + " Database rechecks the Viewer role; the public projection has no private note,"
              + " score or feedback fields.",
          980);
      classDiagram(
          "03 Refinement MVC and provider",
          new String[] {
            "ViewRefinement",
            "ControllerRefinement",
            "ModelRefinement",
            "Database",
            "RefinementProvider",
            "OllamaRefinementProvider",
            "RefinementPrompt"
          },
          new double[][] {
            {30, 30}, {440, 30}, {850, 30}, {850, 440}, {440, 440}, {440, 690}, {30, 440}
          },
          new String[][] {
            {"ControllerRefinement", "ViewRefinement", "updates"},
            {"ControllerRefinement", "ModelRefinement", "delegates"},
            {"ModelRefinement", "Database", "persists review"},
            {"ModelRefinement", "RefinementProvider", "requests wording"},
            {"OllamaRefinementProvider", "RefinementProvider", "realizes"},
            {"OllamaRefinementProvider", "RefinementPrompt", "JSON contract"},
            {"ControllerRefinement", "RefinementPrompt", "copy prompt"}
          },
          "Manual paste/review is always available. Optional local generation runs on a background"
              + " Task. No automatic Apply. Provider input is an immutable core-only snapshot;"
              + " private fields never enter the prompt.",
          1040);
      classDiagram(
          "04 Review data and persistence",
          new String[] {
            "Database", "Tp3LessonServices", "Request", "RefinementContent", "RefinementProposal"
          },
          new double[][] {{30, 30}, {440, 30}, {30, 400}, {440, 480}, {950, 30}},
          new String[][] {
            {"Database", "Tp3LessonServices", "delegates"},
            {"Request", "RefinementContent", "original"},
            {"RefinementProposal", "RefinementContent", "original and suggested"},
            {"Tp3LessonServices", "RefinementProposal", "stores and reviews"},
            {"Tp3LessonServices", "RefinementContent", "fresh core snapshot"}
          },
          "Database synchronizes the shared connection. lessonRefinementReviewDB stores the"
              + " original, suggestion, originating Curator, source and decision. Apply"
              + " locks/rechecks the lesson row and commits its wording plus the review decision"
              + " together. Ownership, category and lock flags are preserved.",
          850);
      sequence(
          "05 Viewer search and explore",
          new String[] {
            "Viewer", "ControllerViewerHome", "ModelViewerHome", "Database", "Tp3LessonServices"
          },
          new String[][] {
            {"0", "1", "Find / Enter with query"},
            {"1", "2", "search(query)"},
            {"2", "3", "searchViewerLessons(query)"},
            {"3", "4", "viewerLessons(query)"},
            {"4", "4", "check persisted Viewer role"},
            {"4", "4", "AND-token core + saved-term SQL"},
            {"4", "3", "return public ViewerLesson list"},
            {"3", "2", "return results"},
            {"2", "1", "render list and match count"},
            {"0", "1", "Open selected lesson"}
          },
          "Explore enters guiViewerLesson and reloads the public projection through"
              + " getViewerLesson(id). Back retains the search query. Blank search lists all;"
              + " missing/deleted lessons and revoked roles produce an error without stale"
              + " details.");
      sequence(
          "06 Prepare refinement suggestion",
          new String[] {
            "Curator", "ControllerRefinement", "ModelRefinement", "RefinementProvider", "Database"
          },
          new String[][] {
            {"0", "1", "Generate with local AI"},
            {"1", "2", "load(lessonId)"},
            {"2", "4", "getAuthenticatedCuratorId + core"},
            {"1", "2", "generate(request, provider)"},
            {"2", "3", "suggest(original core)"},
            {"3", "2", "return proposed wording"},
            {"2", "4", "createRefinementProposal(...)"},
            {"4", "4", "check actor, unchanged core and bounds"},
            {"4", "2", "return PENDING proposal"},
            {"2", "1", "show original and proposed wording"}
          },
          "Manual alternative: Copy AI prompt, use an AI tool, edit/paste the candidate, name its"
              + " source, then Review pasted wording calls prepare(). Neither path edits lessonDB."
              + " The Curator can edit candidate fields before preparing the review.");
      sequence(
          "07 Apply reviewed wording",
          new String[] {
            "Curator", "ControllerRefinement", "ModelRefinement", "Database", "Tp3LessonServices"
          },
          new String[][] {
            {"0", "1", "Apply reviewed wording"},
            {"1", "2", "apply(proposalId)"},
            {"2", "3", "reviewRefinement(id, true)"},
            {"3", "4", "review(id, true)"},
            {"4", "4", "check current Curator and PENDING; BEGIN"},
            {"4", "4", "lock review + lesson; compare original core"},
            {"4", "4", "update core + curatorEdited; set APPLIED"},
            {"4", "4", "COMMIT (or ROLLBACK on failure)"},
            {"4", "1", "return success through model"},
            {"1", "1", "reload current core and show confirmation"}
          },
          "An unrelated Curator, switched/revoked session, stale lesson, missing lesson or repeated"
              + " decision is refused. The transaction leaves ownership, category and locks"
              + " unchanged. A failure cannot leave a partially applied lesson.");
      sequence(
          "08 Discard a suggestion",
          new String[] {"Curator", "ControllerRefinement", "ModelRefinement", "Database"},
          new String[][] {
            {"0", "1", "Discard suggestion"},
            {"1", "2", "discard(proposalId)"},
            {"2", "3", "reviewRefinement(id, false)"},
            {"3", "3", "authorize actor; lock PENDING review"},
            {"3", "3", "set DISCARDED and commit"},
            {"3", "2", "return success"},
            {"2", "1", "reload original lesson"}
          },
          "Discard changes the review record only. It never updates lesson wording. The same"
              + " proposal cannot be applied after being discarded.");
      states();
      TransactionManager.endTransaction();
      project.saveAs(args[0]);
      System.out.println("Saved native Astah model: " + args[0]);
      project.close();
    } catch (Exception e) {
      TransactionManager.abortTransaction();
      throw e;
    }
    System.exit(0);
  }
}
