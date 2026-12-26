package com.crashcushion.displaytext;

import org.jspecify.annotations.Nullable;

/** Added to BufferBuilder, to write many vertices without a call for each part of each one. */
public interface DirectBuffer {
	/** null if the vertices have to be written the normal way */
	@Nullable VertexLayout displaytext$layout();

	/** Memory for this many vertices. All of it has to be filled right away. */
	long displaytext$reserve(int vertices);
}
