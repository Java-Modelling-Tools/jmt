package NetStrategies.ImpatienceStrategies;

import jmt.common.exception.IncorrectDistributionParameterException;
import NetStrategies.ImpatienceStrategies.ImpatienceMeasurement.DoubleValueImpatienceMeasurement;
import NetStrategies.ImpatienceStrategies.ImpatienceMeasurement.ImpatienceMeasurement;
import random.Distribution;
import random.Parameter;
import org.apache.commons.lang3.mutable.MutableDouble;

/**
 * Reneging impatience strategy: jobs abandon the queue after waiting for a given time.
 */
/**
 * Reneging impatience strategy: jobs abandon the queue after waiting for a given time.
 */
/**
 * Reneging impatience strategy: jobs abandon the queue after waiting for a given time.
 */
/**
 * Reneging impatience strategy: jobs abandon the queue after waiting for a given time.
 */
public class Reneging implements Impatience {

  private Distribution distribution;
  private Parameter parameter;
  private ImpatienceType impatienceType;

  public Reneging(Distribution distribution, Parameter parameter) {
    this.distribution = distribution;
    this.parameter = parameter;

    if (distribution != null && parameter != null) {
      impatienceType = ImpatienceType.RENEGING;
    }
  }

  @Override
  public ImpatienceType impatienceType() {
    return impatienceType;
  }

  @Override
  public boolean isImpatienceType(ImpatienceType type) {
    return impatienceType == type;
  }

  @Override
  public void generateImpatience(ImpatienceMeasurement impatienceObject) {
    if (!(impatienceObject instanceof DoubleValueImpatienceMeasurement)) {
      throw new IllegalArgumentException("Supplied argument for generateImpatience() method in "
          + "Reneging must be of type DoubleValueImpatienceMeasurement.");
    }

    double renegingDelay = 0.0;

    try {
      renegingDelay = distribution.nextRand(parameter);
      if (renegingDelay < 0.0) {
        renegingDelay = 0.0;
      }
    } catch (IncorrectDistributionParameterException e) {
      e.printStackTrace();
    }

    MutableDouble impatienceObjectAsDouble = (DoubleValueImpatienceMeasurement) impatienceObject;
    impatienceObjectAsDouble.setValue(renegingDelay);
  }
}
