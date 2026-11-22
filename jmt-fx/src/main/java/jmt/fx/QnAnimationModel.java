package jmt.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The small queueing network that runs on the start screen: three stations, five links, ten jobs that
 * wait in a station for its residence time and then travel along a random outgoing link. Same layout,
 * speed and residence times as the Swing {@code SampleQNAnimation}; time is passed in, so it can be tested.
 */
public final class QnAnimationModel {

	public static final int WIDTH = 198, HEIGHT = 98;
	/** Pixels per millisecond along a link. */
	public static final double JOB_SPEED = 0.075;

	public record Pt(double x, double y) {
	}

	public static final class Station {
		public final Pt center;
		public final long residenceMillis;

		Station(Pt center, long residenceMillis) {
			this.center = center;
			this.residenceMillis = residenceMillis;
		}
	}

	public static final class Link {
		public final List<Pt> points;
		public final int from, to;
		final double length;

		Link(int from, int to, Pt... pts) {
			this.from = from;
			this.to = to;
			this.points = List.of(pts);
			double len = 0;
			for (int i = 0; i + 1 < pts.length; i++) {
				len += Math.hypot(pts[i + 1].x - pts[i].x, pts[i + 1].y - pts[i].y);
			}
			this.length = len;
		}

		/** Point at {@code distance} pixels from the start, clamped to the end. */
		Pt at(double distance) {
			double d = distance;
			for (int i = 0; i + 1 < points.size(); i++) {
				Pt a = points.get(i), b = points.get(i + 1);
				double seg = Math.hypot(b.x - a.x, b.y - a.y);
				if (d <= seg && seg > 0) {
					return new Pt(a.x + (b.x - a.x) * d / seg, a.y + (b.y - a.y) * d / seg);
				}
				d -= seg;
			}
			return points.get(points.size() - 1);
		}
	}

	public static final class Job {
		/** Station it waits in, or -1 while travelling. */
		public int station;
		public Link link;
		long since;
		/** Index into {@link #JOB_COLORS}. */
		public final int colorIndex;
		public Pt position;

		Job(int station, long since, int colorIndex, Pt position) {
			this.station = station;
			this.since = since;
			this.colorIndex = colorIndex;
			this.position = position;
		}

		public boolean visible() {
			return link != null;
		}
	}

	/** RGB of the job dots: red, yellow, blue, grey, green. */
	public static final int[][] JOB_COLORS = { { 255, 0, 0 }, { 255, 255, 0 }, { 0, 0, 255 }, { 100, 100, 100 }, { 0, 255, 0 } };

	public final List<Station> stations = new ArrayList<>();
	public final List<Link> links = new ArrayList<>();
	public final List<Job> jobs = new ArrayList<>();
	private final Random random;

	public QnAnimationModel(Random random, long now) {
		this.random = random;
		int x = 16, y = -3;
		stations.add(new Station(new Pt(120 + x, 40 + y), 500));
		stations.add(new Station(new Pt(50 + x, 60 + y), 100));
		stations.add(new Station(new Pt(120 + x, 75 + y), 500));
		links.add(new Link(1, 2, new Pt(70 + x, 60 + y), new Pt(90 + x, 60 + y), new Pt(90 + x, 75 + y), new Pt(100 + x, 75 + y)));
		links.add(new Link(1, 0, new Pt(70 + x, 60 + y), new Pt(90 + x, 60 + y), new Pt(90 + x, 40 + y), new Pt(100 + x, 40 + y)));
		links.add(new Link(0, 1, new Pt(140 + x, 40 + y), new Pt(150 + x, 40 + y), new Pt(150 + x, 95 + y), new Pt(15 + x, 95 + y),
				new Pt(15 + x, 60 + y), new Pt(30 + x, 60 + y)));
		links.add(new Link(2, 1, new Pt(140 + x, 75 + y), new Pt(150 + x, 75 + y), new Pt(150 + x, 95 + y), new Pt(15 + x, 95 + y),
				new Pt(15 + x, 60 + y), new Pt(30 + x, 60 + y)));
		links.add(new Link(1, 1, new Pt(70 + x, 60 + y), new Pt(80 + x, 60 + y), new Pt(80 + x, 35 + y), new Pt(20 + x, 35 + y),
				new Pt(20 + x, 60 + y), new Pt(30 + x, 60 + y)));
		for (int i = 0; i < 10; i++) {
			int s = i % stations.size();
			jobs.add(new Job(s, now, random.nextInt(JOB_COLORS.length), stations.get(s).center));
		}
	}

	/** Advances every job to time {@code now} (milliseconds). */
	public void step(long now) {
		for (Job j : jobs) {
			if (j.link == null) {
				if (now - j.since >= stations.get(j.station).residenceMillis) {
					List<Link> out = new ArrayList<>();
					for (Link l : links) {
						if (l.from == j.station) {
							out.add(l);
						}
					}
					j.link = out.get(random.nextInt(out.size()));
					j.since = now;
					j.station = -1;
					j.position = j.link.points.get(0);
				}
			} else {
				double travelled = (now - j.since) * JOB_SPEED;
				if (travelled >= j.link.length) {
					j.station = j.link.to;
					j.link = null;
					j.since = now;
					j.position = stations.get(j.station).center;
				} else {
					j.position = j.link.at(travelled);
				}
			}
		}
	}
}
