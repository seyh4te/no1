package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.entity.CategoryEntity
import com.example.domain.model.TransactionType
import com.example.ui.components.MyMoneyCard
import com.example.ui.theme.LocalMoneyColors
import com.example.utils.CategoryIconMapper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    categories: List<CategoryEntity>,
    onSaveCategory: (id: Long, name: String, type: TransactionType, iconKey: String, colorHex: Long) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val moneyColors = LocalMoneyColors.current
    var selectedTab by remember { mutableStateOf(TransactionType.EXPENSE) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    val filtered = remember(categories, selectedTab) {
        categories.filter { it.type == selectedTab.name }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.categories_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_category_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.categories_add)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == TransactionType.EXPENSE,
                        onClick = { selectedTab = TransactionType.EXPENSE },
                        label = { Text(stringResource(R.string.label_expense)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = moneyColors.expense,
                            selectedLabelColor = Color.White
                        )
                    )
                    FilterChip(
                        selected = selectedTab == TransactionType.INCOME,
                        onClick = { selectedTab = TransactionType.INCOME },
                        label = { Text(stringResource(R.string.label_income)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = moneyColors.income,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("categories_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { cat ->
                        val catColor = CategoryIconMapper.adaptiveColor(cat.colorHex, moneyColors.isDark)
                        val label = CategoryIconMapper.localizedCategoryName(
                            context,
                            cat.name,
                            cat.localizationKey
                        )
                        MyMoneyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(catColor.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIconMapper.iconFor(cat.iconKey),
                                        contentDescription = label,
                                        tint = catColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = moneyColors.cardElevated
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (cat.isDefault) R.string.categories_default_badge
                                                else R.string.categories_custom_badge
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = moneyColors.textSecondary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (!cat.isDefault) {
                                    IconButton(onClick = { editingCategory = cat }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.action_edit)
                                        )
                                    }
                                    IconButton(onClick = { onDeleteCategory(cat) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = moneyColors.expense
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingCategory != null) {
        val editing = editingCategory
        QuickCategoryDialog(
            initialType = editing?.let {
                runCatching { TransactionType.valueOf(it.type) }.getOrDefault(selectedTab)
            } ?: selectedTab,
            initialName = editing?.name ?: "",
            initialIconKey = editing?.iconKey ?: "other",
            initialColorHex = editing?.colorHex ?: CategoryIconMapper.availableColorPalette.first(),
            onDismiss = {
                showCreateDialog = false
                editingCategory = null
            },
            onSave = { name, type, iconKey, colorHex ->
                onSaveCategory(editing?.id ?: 0L, name, type, iconKey, colorHex)
                showCreateDialog = false
                editingCategory = null
            }
        )
    }
}
