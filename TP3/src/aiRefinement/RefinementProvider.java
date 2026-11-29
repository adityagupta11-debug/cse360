package aiRefinement;

import entityClasses.RefinementContent;

/**
 * KAN-31 provider boundary. Production uses optional local Ollama; tests inject explicit fixtures.
 * No spelling heuristic is represented as an AI model. Tested by RefinementFeatureTest.
 *
 * @author Kanish Garg
 */
public interface RefinementProvider {
  RefinementContent suggest(RefinementContent original) throws Exception;

  String source();
}
