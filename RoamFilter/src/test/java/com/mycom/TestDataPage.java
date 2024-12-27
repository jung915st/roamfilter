package com.mycom;

import org.apache.wicket.util.tester.BaseWicketTester;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class TestDataPage extends BaseWicketTester {

  private WicketTester tester;

  @BeforeEach
  public void setUp() {
    tester = new WicketTester();
  }

  @Test
  public void testRenderDataPage() {
    // start and render the test page
    tester.startPage(DataPage.class);

    // assert rendered page class
    tester.assertRenderedPage(DataPage.class);
    //tester.assertLabel("htmLabel", "htmLabel");
  }

}
