package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/**
 * Standard M245 modal sheet that prevents accidental dismissal when users scroll
 * downward or touch near the top/scrim. It closes ONLY via explicit X / Batal / Tutup
 * buttons inside the sheet content (or controlled Back press when permitted).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockedModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    allowBackPressDismiss: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target -> target != SheetValue.Hidden }
    )

    // Consume leftover downward scroll/fling so scrolling inside the modal never drags or closes the sheet.
    val blockSheetDragConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = Offset(0f, available.y)

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity
            ): Velocity = Velocity(0f, available.y)
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (allowBackPressDismiss) {
                onDismissRequest()
            }
        },
        sheetState = sheetState,
        modifier = modifier,
        containerColor = containerColor,
        dragHandle = null,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = allowBackPressDismiss
        ),
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .nestedScroll(blockSheetDragConnection)
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                content()
            }
        }
    )
}
